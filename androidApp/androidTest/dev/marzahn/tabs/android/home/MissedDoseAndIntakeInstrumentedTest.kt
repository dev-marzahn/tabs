package dev.marzahn.tabs.android.home

import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isNotFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.assertStatusDirectlyBelowAmount
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.runShellCommand
import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.home.HomeScheduleLoader
import dev.marzahn.tabs.ui.home.HomeScreen
import dev.marzahn.tabs.ui.home.HomeViewModel
import dev.marzahn.tabs.ui.home.TodayListNavigation
import dev.marzahn.tabs.ui.home.TodayTopBarNavigation
import dev.marzahn.tabs.ui.intake.IntakeFormScreen
import dev.marzahn.tabs.ui.intake.IntakeFormViewModel
import dev.marzahn.tabs.ui.intake.IntakeNoticeHolder
import dev.marzahn.tabs.ui.intake.IntakeTarget
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import dev.marzahn.tabs.ui.home.HomeUiState
import dev.marzahn.tabs.ui.intake.IntakeUiState
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.koin.core.context.GlobalContext
import kotlin.time.Clock
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class MissedDoseAndIntakeInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private val fixture = Fixture()

  @Test
  fun discardClosesWhileTheSaveErrorIsVisible() {
    val vm = fixture.intakeViewModel(IntakeTarget.Edit(fixture.intakeId))
    var closed = false
    show(vm, FontScale.Default, { IntakeFormScreen(vm, onClose = { closed = true }) }) {
      fixture.failWrites = true
      compose.runOnIdle {
        vm.onAmountChange("2")
        vm.onSave()
      }
      vm.uiState.awaitState("Intake form to finish saving") { state -> state is IntakeUiState.Form && !state.isSaving }
      compose.onNodeWithText("Couldn't save that change. Try again.").assertExists()
      compose.runOnIdle { vm.onRequestClose() }
      compose.onNodeWithText("Discard").performClick()
      compose.runOnIdle { assertTrue(closed) }
    }
  }

  @Test
  fun removeIsAnInlineAction() {
    val vm = fixture.intakeViewModel(IntakeTarget.Edit(fixture.intakeId))
    show(vm, FontScale.Default, { IntakeFormScreen(vm, onClose = {}) }) {
      val remove = compose.onNodeWithText("Remove intake").performScrollTo().getUnclippedBoundsInRoot()
      val save = compose.onNodeWithText("Save").getUnclippedBoundsInRoot()
      assertTrue(remove.right - remove.left < save.right - save.left)
      assertTrue(remove.bottom - remove.top <= 48.dp)
    }
  }

  @After
  fun tearDown() {
    fixture.close()
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun todayShowsTheMissedDoseAndItsSheetInLightDarkAndLargeFont() {
    FontScale.entries.forEach { fontScale ->
      showToday(fontScale) { capture ->
        compose.onNodeWithText("Missed").assertIsDisplayed()
        capture("today")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("not scheduled", substring = true))
        compose.onNodeWithText("not scheduled", substring = true).assertExists()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Missed"))
        compose.onNodeWithText("Missed").performClick()
        compose.waitUntilExactlyOneExists(
          hasText("Not answered in time. If you took it, record when."),
          UI_STATE_TIMEOUT_MS,
        )
        compose.onNodeWithText("Mark as taken").assertExists()
        capture("missed-sheet")
      }
    }
  }

  @Test
  fun atLargeFontScalesTodaysStatusSitsDirectlyBelowTheAmount() {
    fixture.skipTheDueDose()
    listOf(FontScale.OneAndAHalf, FontScale.Double).forEach { fontScale ->
      showToday(fontScale) { capture ->
        compose.assertStatusDirectlyBelowAmount("Examplin 10 mg", amount = "1 tablet", status = "Missed")
        compose.assertStatusDirectlyBelowAmount("Demoxil 250 mg", amount = "1 capsule", status = "Taken")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Skipped"))
        compose.assertStatusDirectlyBelowAmount("Examplin 10 mg", amount = "1 tablet", status = "Skipped")
        capture("today-answered")
      }
    }
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun atDoubleFontScaleADueDoseBelowEveryNoticeCanBeAnswered() {
    val viewModel = fixture.homeViewModel(FixedPermissions(areGranted = false), restoredNotice())
    showToday(FontScale.Double, viewModel) { capture ->
      val list = compose.onNode(hasScrollToNodeAction())
      compose.onNodeWithText("Tuesday 15 December 2026", substring = true).assertExists()
      capture("today-restored-every-notice")
      val dueDose = hasContentDescription("1 tablet, due", substring = true)
      list.performScrollToNode(dueDose)
      compose.onNode(dueDose).performClick()
      compose.waitUntilExactlyOneExists(hasText("Take"), UI_STATE_TIMEOUT_MS)
      compose.onNodeWithText("Take").performClick()
      compose.waitUntilDoesNotExist(dueDose, UI_STATE_TIMEOUT_MS)
    }
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun closingTheRestoreNoticeMovesFocusToTheNextItem() {
    showTodayWithEachItemBelowTheRestoreNotice { nextItem, capture ->
      capture("today-restored")
      compose.onNodeWithText("Close").performClick()
      compose.waitUntilExactlyOneExists(isFocused() and nextItem, UI_STATE_TIMEOUT_MS)
      compose.onNodeWithText("Restored from Android's backup").assertDoesNotExist()
    }
  }

  @Test
  fun theNextItemCanBeFocusedAFrameBeforeItIsSoThatTalkBackHearsOfTheMove() {
    showTodayWithEachItemBelowTheRestoreNotice { nextItem, _ ->
      val close = compose.awaitNode(hasText("Close"))
      compose.mainClock.autoAdvance = false
      close.performClick()
      compose.waitUntil(UI_STATE_TIMEOUT_MS) {
        compose.mainClock.advanceTimeByFrame()
        compose.onAllNodesWithText("Restored from Android's backup").fetchSemanticsNodes().isEmpty()
      }
      compose.onNode(isNotFocused() and nextItem).assertExists()
      compose.mainClock.autoAdvance = true
    }
  }

  @Test
  fun withEveryMedicationArchivedClosingTheOnlyNoticeKeepsFocusOnTheTextBelowIt() {
    fixture.archiveEveryMedication()
    val viewModel = fixture.homeViewModel(deviceRestoreNotice = restoredNotice())
    showToday(FontScale.Default, viewModel) {
      val close = compose.awaitNode(hasText("Close"))
      close.performClick()
      compose.awaitNode(isFocused() and hasText("archived", substring = true))
      close.assertDoesNotExist()
    }
  }

  @Test
  fun closingTheRestoreNoticeAfterScrollingShowsTheNextItemBelowTheExpandedHeader() {
    listOf(FontScale.Default, FontScale.Double).forEach { fontScale ->
      showTodayWithEachItemBelowTheRestoreNotice(fontScale) { nextItem, _ ->
        assertClosingAfterScrollingShowsBelowTheExpandedHeader(nextItem)
      }
    }
  }

  @Test
  fun withEveryMedicationArchivedClosingTheRestoreNoticeAfterScrollingPutsTheNextNoticeInItsPlace() {
    fixture.archiveEveryMedication()
    val viewModel = fixture.homeViewModel(FixedPermissions(areGranted = false), restoredNotice())
    showToday(FontScale.Double, viewModel) {
      val restoredTitleTop = topOfText("Restored from Android's backup")
      assertClosingAfterScrollingShowsBelowTheExpandedHeader(hasText("Notifications are off"))
      assertEquals(restoredTitleTop, topOfText("Notifications are off"))
    }
  }

  @OptIn(ExperimentalTestApi::class)
  private fun assertClosingAfterScrollingShowsBelowTheExpandedHeader(nextItem: SemanticsMatcher) {
    val expandedHeaderBottom = headerBottom()
    scrollToTheEndOfTheRestoreNotice()
    assertTrue("The header collapses while Today scrolls", headerBottom() < expandedHeaderBottom)
    compose.onNodeWithText("Close").performClick()
    compose.waitUntilExactlyOneExists(isFocused() and nextItem, UI_STATE_TIMEOUT_MS)
    compose.onNode(isFocused() and nextItem).assertIsDisplayed()
    assertEquals(expandedHeaderBottom, headerBottom())
  }

  private fun topOfText(text: String): Dp =
    compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top

  private fun headerBottom(): Dp = compose.onNode(hasScrollAction()).getUnclippedBoundsInRoot().top

  private fun scrollToTheEndOfTheRestoreNotice() {
    val today = compose.onNode(hasScrollAction())
    val close = compose.onNodeWithText("Close")
    val distanceToClose = close.fetchSemanticsNode().positionInRoot.y - today.fetchSemanticsNode().positionInRoot.y
    today.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> val _ = scrollBy(0f, distanceToClose) }
  }

  private fun showTodayWithEachItemBelowTheRestoreNotice(
    fontScale: FontScale = FontScale.Default,
    verify: (nextItem: SemanticsMatcher, capture: (String) -> Unit) -> Unit,
  ) {
    mapOf(false to "Notifications are off", true to "8:00").forEach { (areGranted, nextItem) ->
      val viewModel = fixture.homeViewModel(FixedPermissions(areGranted), restoredNotice())
      showToday(fontScale, viewModel) { capture -> verify(hasText(nextItem, substring = true), capture) }
    }
  }

  private fun restoredNotice() = FakeDeviceRestoreNotice(backedUpAt = Instant.parse("2026-12-15T02:00:00Z"))

  private fun showToday(
    fontScale: FontScale,
    viewModel: HomeViewModel = fixture.homeViewModel(),
    verify: ((String) -> Unit) -> Unit,
  ) {
    show(viewModel, fontScale, {
      HomeScreen(
        onAddMedication = {},
        topBarNavigation = TodayTopBarNavigation({}, {}, {}),
        listNavigation = TodayListNavigation(onLogIntake = {}, onEditIntake = {}, onAddRefill = {}),
        viewModel = viewModel,
        savedNoticeHolder = SavedMedicationNoticeHolder(),
        intakeNoticeHolder = IntakeNoticeHolder(),
      )
    }, verify)
  }

  @Test
  fun loggingAnIntakeShowsTheFormInLightDarkAndLargeFont() {
    FontScale.entries.forEach { fontScale ->
      val vm = fixture.intakeViewModel(IntakeTarget.Log(fixture.samplexId))
      show(vm, fontScale, { IntakeFormScreen(vm, onClose = {}) }) { capture ->
        compose.onNodeWithText("Samplex", substring = true).assertExists()
        compose.onNodeWithText("(now)", substring = true).assertExists()
        compose.runOnIdle {
          vm.onAmountChange("1")
          vm.onFractionToggle(AmountFraction.Half)
        }
        compose.onNodeWithContentDescription("Add a half").assertIsOn()
        compose.onNodeWithText("Today, now or earlier.").assertExists()
        capture("log-intake")
      }
    }
  }

  private fun <T : Any> StateFlow<T>.awaitState(condition: String, predicate: (T) -> Boolean) {
    val state = runBlocking {
      withTimeoutOrNull(UI_STATE_TIMEOUT_MS) { first(predicate) }
    }
    assertTrue("Timed out after $UI_STATE_TIMEOUT_MS ms waiting for $condition", state != null)
  }

  private fun show(
    vm: androidx.lifecycle.ViewModel,
    fontScale: FontScale,
    content: @Composable () -> Unit,
    verify: ((String) -> Unit) -> Unit,
  ) {
    val isDark = mutableStateOf(false)
    try {
      when (vm) {
        is IntakeFormViewModel ->
          vm.uiState.awaitState("Intake form to finish loading") { it !is IntakeUiState.Loading }
        is HomeViewModel -> vm.uiState.awaitState("Today to finish loading") { it !is HomeUiState.Loading }
      }
      val context = InstrumentationRegistry.getInstrumentation().targetContext
      val intent = android.content.Intent(context, MainActivity::class.java)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION)
      ActivityScenario.launch<MainActivity>(intent).use { scenario ->
        scenario.onActivity { activity ->
          activity.setContent {
            val density = Density(LocalDensity.current.density, fontScale.value)
            CompositionLocalProvider(LocalDensity provides density) {
              TabsTheme(darkTheme = isDark.value, content = content)
            }
          }
        }
        verify { name ->
          listOf(false, true).forEach { dark ->
            compose.runOnIdle { isDark.value = dark }
            compose.waitForIdle()
            saveStill("$name-${if (dark) "dark" else "light"}${fontScale.suffix}")
          }
        }
      }
    } finally {
      vm.viewModelScope.cancel()
    }
  }

  private fun saveStill(name: String) {
    val directory = InstrumentationRegistry.getArguments().getString(STILLS_ARGUMENT) ?: return
    runShellCommand("screencap -p $directory/$name.png")
  }

  private enum class FontScale(val value: Float, val suffix: String) {
    Default(1f, ""),
    OneAndAHalf(1.5f, "-150"),
    Double(2f, "-200"),
  }

  private class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
  }

  private class Fixture {
    private val utc = TimeZone.UTC
    private val db = Room.inMemoryDatabaseBuilder<TabsDatabase>(
      InstrumentationRegistry.getInstrumentation().targetContext,
    ).setDriver(BundledSQLiteDriver()).build()
    private val clock = MutableClock(Instant.parse("2026-12-15T07:00:00Z"))
    private val timeZoneProvider = TimeZoneProvider { utc }
    private val scheduler = object : ReminderScheduler {
      override val exactAlarmsAllowed: Boolean = true
      override suspend fun reschedule() = Unit
    }
    var failWrites = false
    private val tx = object : dev.marzahn.tabs.logic.database.TransactionRunner {
      private val room = RoomTransactionRunner(db)
      override suspend fun <T> runInTransaction(block: suspend () -> T): T {
        check(!failWrites)
        return room.runInTransaction(block)
      }
    }
    private val versioning = ScheduleVersioning(db.scheduleDao())
    private val schedules = ScheduleRepository(
      db.scheduleDao(),
      versioning,
      db.medicationDao(),
      tx,
      scheduler,
      clock,
      timeZoneProvider,
    )
    private val medications =
      MedicationRepository(db.medicationDao(), db.stockDao(), versioning, db.intakeDao(), tx, scheduler, clock)
    private val intakes = IntakeRepository(tx, db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
    private val unscheduled =
      UnscheduledIntakeRepository(db.intakeDao(), db.medicationDao(), tx, clock, timeZoneProvider)
    private val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
    val intakeId: Long
      get() = runBlocking { unscheduled.forDate(LocalDate(2026, 12, 15)).single().id }
    val samplexId: Long

    init {
      samplexId = runBlocking { seed() }
    }

    private suspend fun seed(): Long {
      val today = LocalDate(2026, 12, 15)
      addDaily("Examplin", "10 mg", MedicationForm.Tablet, "tablet", LocalTime(8, 0), LocalTime(18, 0))
      val demoxil = addDaily("Demoxil", "250 mg", MedicationForm.Capsule, "capsule", LocalTime(9, 0))
      addDaily("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
      val samplex = medications.add(
        Medication(
          name = "Samplex",
          strength = "200 mg",
          form = MedicationForm.Tablet,
          unit = "tablet",
          isAsNeeded = true,
        ),
      )
      clock.current = Instant.parse("2026-12-15T09:04:00Z")
      val demoxilDose = doses.forDate(today, utc).first { it.dose.medication.id == demoxil.id }
      intakes.recordTakenForDose(demoxilDose.dose.ref, demoxil.id, Amount.parse("1"), clock.current, clock.current)
      clock.current = Instant.parse("2026-12-15T19:05:00Z")
      unscheduled.record(
        samplex.id,
        UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-12-15T11:15:00Z"), clock.current, utc),
      )
      return samplex.id
    }

    private suspend fun addDaily(
      name: String,
      strength: String,
      form: MedicationForm,
      unit: String,
      vararg times: LocalTime,
    ): Medication {
      val medication = medications.add(Medication(name = name, strength = strength, form = form, unit = unit))
      schedules.add(
        medicationId = medication.id,
        times = times.map { ScheduleTime(it, Amount.parse("1")) },
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 12, 14),
      )
      return medication
    }

    fun skipTheDueDose() = runBlocking {
      val due = doses.dueAt(Instant.parse("2026-12-15T18:00:00Z"), utc).single()
      intakes.record(Intake.Skipped(medicationId = due.medication.id, dose = due.ref, skippedAt = clock.current))
    }

    fun archiveEveryMedication() = runBlocking {
      medications.observeActive().first().forEach { medications.archive(it.id) }
    }

    fun homeViewModel(
      permissions: ReminderPermissions = FixedPermissions(areGranted = true),
      deviceRestoreNotice: DeviceRestoreNotice = FakeDeviceRestoreNotice(),
    ): HomeViewModel = HomeViewModel(
      scheduleLoader = HomeScheduleLoader(
        medicationRepository = medications,
        scheduleRepository = schedules,
        intakeRepository = intakes,
        unscheduledIntakeRepository = unscheduled,
        doses = doses,
        lowStocks = LowStocks(
          doses,
          StockRepository(db.medicationDao(), db.stockDao(), tx, clock),
          tx,
          { flowOf(Unit) },
          timeZoneProvider,
        ),
      ),
      intakeRepository = intakes,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      reminderPermissions = permissions,
      reminderScheduler = scheduler,
      deviceRestoreNotice = deviceRestoreNotice,
      doseSheetSnooze = doseSheetSnooze(doses, permissions, clock, timeZoneProvider, tx),
      restoreFileChooser = GlobalContext.get().get(),
    )

    fun intakeViewModel(target: IntakeTarget): IntakeFormViewModel = IntakeFormViewModel(
      target = target,
      medicationRepository = medications,
      unscheduledIntakeRepository = unscheduled,
      noticeHolder = IntakeNoticeHolder(),
      clock = clock,
      timeZoneProvider = timeZoneProvider,
    )

    fun close() {
      db.close()
    }
  }

  private class FixedPermissions(private val areGranted: Boolean) : ReminderPermissions {
    override fun currentState(): ReminderPermissionState = ReminderPermissionState(
      notificationsRequired = !areGranted,
      notificationsGranted = areGranted,
      exactAlarmsRequired = !areGranted,
      exactAlarmsGranted = areGranted,
    )

    override suspend fun requestNotifications() = areGranted
    override fun openNotificationSettings() = Unit
    override fun openExactAlarmSettings() = Unit
  }

  private companion object {
    const val UI_STATE_TIMEOUT_MS = 10_000L
    const val STILLS_ARGUMENT = "stills"
  }
}
