package dev.marzahn.tabs.android.history

import android.content.res.Configuration
import android.graphics.Color
import android.view.ContextThemeWrapper
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runEmptyComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.assertListDisplaysText
import dev.marzahn.tabs.android.assertStatusDirectlyBelowAmount
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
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
import dev.marzahn.tabs.ui.history.HistoryScreen
import dev.marzahn.tabs.ui.history.HistoryTab
import dev.marzahn.tabs.ui.history.HistoryViewModel
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HistoryScreenInstrumentedTest {

  private val utc = TimeZone.UTC

  @Test
  fun rendersDayHistoryWithArchivedRowInLightDarkAndLargeFontScale() = runEmptyComposeUiTest {
    val fixture = createPopulatedFixture()
    try {
      val viewModel = fixture.createViewModel()
      viewModel.selectDate(LocalDate(2026, 12, 8))

      var darkTheme by mutableStateOf(false)
      var fontScale by mutableFloatStateOf(1f)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { darkTheme }, { fontScale })
        waitUntilExactlyOneExists(hasText("Tuesday 8 December"), WINDOW_UPDATE_TIMEOUT_MS)
        assertListDisplaysText("Examplin 10 mg")
        assertListDisplaysText("Samplex 200 mg")
        assertListDisplaysText("Placebrin 1 mg")
        assertListDisplaysText("½ tablet · archived")
        assertListDisplaysText("Testorin 20 mg")
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        waitUntil("light theme renders", WINDOW_UPDATE_TIMEOUT_MS) {
          averageBodyLuminance() > LIGHT_LUMINANCE_MIN
        }
        val lightLuminance = averageBodyLuminance()
        val normalRowHeight = textHeight("Examplin 10 mg")

        runOnIdle { darkTheme = true }
        waitUntil("dark theme renders", WINDOW_UPDATE_TIMEOUT_MS) {
          averageBodyLuminance() < DARK_LUMINANCE_MAX
        }
        val darkLuminance = averageBodyLuminance()
        assertTrue(
          "Expected luminance drop > $MIN_THEME_LUMINANCE_DELTA ($lightLuminance -> $darkLuminance)",
          lightLuminance - darkLuminance > MIN_THEME_LUMINANCE_DELTA,
        )
        onNodeWithText("Tuesday 8 December").assertIsDisplayed()

        runOnIdle {
          darkTheme = false
          fontScale = 2f
        }
        waitForIdle()
        val finalRowHeight = textHeight("Examplin 10 mg")
        assertTrue(
          "Expected Examplin row height > $normalRowHeight at 200% font scale, was $finalRowHeight",
          finalRowHeight > normalRowHeight,
        )
        onNodeWithText("Tuesday 8 December").assertIsDisplayed()
      }
    } finally {
      fixture.close()
    }
  }

  @Test
  fun rendersAdherenceInLightDarkAndLargeFontScale() = runEmptyComposeUiTest {
    val fixture = createPopulatedFixture()
    try {
      val viewModel = fixture.createViewModel()
      viewModel.selectTab(HistoryTab.Adherence)

      var darkTheme by mutableStateOf(false)
      var fontScale by mutableFloatStateOf(1f)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { darkTheme }, { fontScale })
        waitUntilAtLeastOneExists(hasText("Last 7 days"), WINDOW_UPDATE_TIMEOUT_MS)
        onAllNodesWithText("Last 30 days").onFirst().assertIsDisplayed()
        assertListDisplaysText("Nothing to count yet. A dose counts once it's taken, skipped or missed.")
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        waitUntil("light theme renders", WINDOW_UPDATE_TIMEOUT_MS) {
          averageBodyLuminance() > LIGHT_LUMINANCE_MIN
        }
        val lightLuminance = averageBodyLuminance()
        val normalCardHeight = textHeight("Demoxil 250 mg")

        runOnIdle { darkTheme = true }
        waitUntil("dark theme renders", WINDOW_UPDATE_TIMEOUT_MS) {
          averageBodyLuminance() < DARK_LUMINANCE_MAX
        }
        assertTrue(lightLuminance - averageBodyLuminance() > MIN_THEME_LUMINANCE_DELTA)
        onAllNodesWithText("Last 7 days").onFirst().assertIsDisplayed()

        runOnIdle {
          darkTheme = false
          fontScale = 2f
        }
        waitForIdle()
        val finalCardHeight = textHeight("Demoxil 250 mg")
        assertTrue(
          "Expected Demoxil card height > $normalCardHeight at 200% font scale, was $finalCardHeight",
          finalCardHeight > normalCardHeight,
        )
        onNodeWithText("Demoxil 250 mg").assertIsDisplayed()
      }
    } finally {
      fixture.close()
    }
  }

  @Test
  fun rendersEmptyDayBetweenRecordedDaysAndEmptyAdherencePeriodAndEmptyAdherenceTab() = runEmptyComposeUiTest {
    val gapFixture = createEmptyDayAndSinglePeriodFixture()
    try {
      val viewModel = gapFixture.createViewModel()
      viewModel.selectDate(LocalDate(2026, 12, 2))

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { false }, { 1f })
        waitUntilExactlyOneExists(hasText("Nothing recorded"), WINDOW_UPDATE_TIMEOUT_MS)
        onNodeWithText("No doses or intakes on this day.").assertExists()

        runOnIdle { viewModel.selectTab(HistoryTab.Adherence) }
        waitUntilExactlyOneExists(hasText("Examplin 10 mg"), WINDOW_UPDATE_TIMEOUT_MS)
        assertListDisplaysText("Nothing to count yet")
        assertListDisplaysText("0 of 2 taken")
        assertListDisplaysText("Veltorin 5 mg")
        assertListDisplaysText("Nothing to count yet. A dose counts once it's taken, skipped or missed.")
      }
    } finally {
      gapFixture.close()
    }

    val asNeededOnlyFixture = createAsNeededOnlyFixture()
    try {
      val viewModel = asNeededOnlyFixture.createViewModel()
      viewModel.selectTab(HistoryTab.Adherence)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { false }, { 1f })
        waitUntilExactlyOneExists(hasText("Nothing to count yet"), WINDOW_UPDATE_TIMEOUT_MS)
        onNodeWithText(
          "Adherence counts the doses of medications with a schedule. Medications taken as needed aren't counted.",
        ).assertExists()
      }
    } finally {
      asNeededOnlyFixture.close()
    }
  }

  @Test
  fun atLargeFontScalesAStatusSitsDirectlyBelowTheAmount() = atEachLargeFontScale {
    assertStatusDirectlyBelowAmount("Examplin 10 mg", amount = "1 tablet", status = "Missed")
    assertStatusDirectlyBelowAmount("Samplex 200 mg", amount = "2 tablets · not scheduled", status = "Taken")
    assertListDisplaysText("Demoxil 250 mg")
    assertStatusDirectlyBelowAmount("Demoxil 250 mg", amount = "1 capsule", status = "Taken")
    assertListDisplaysText("Testorin 20 mg")
    assertStatusDirectlyBelowAmount("Testorin 20 mg", amount = "1 capsule", status = "Skipped")
  }

  @Test
  fun atLargeFontScalesTheMissedSheetOpensWithItsFootWholeOnScreen() = atEachLargeFontScale { navigationBarTop ->
    onNodeWithText("Examplin 10 mg").performClick()
    waitUntilExactlyOneExists(hasText("Mark as taken"), WINDOW_UPDATE_TIMEOUT_MS)
    assertWholeAbove(navigationBarTop, "Mark as taken")

    onNodeWithText("Mark as taken").performClick()
    waitUntilDoesNotExist(hasText("Mark as taken"), WINDOW_UPDATE_TIMEOUT_MS)
    onNodeWithText("Examplin 10 mg").performClick()
    waitUntilExactlyOneExists(hasText("Clear answer"), WINDOW_UPDATE_TIMEOUT_MS)
    assertWholeAbove(navigationBarTop, "Clear answer")
    assertWholeAbove(navigationBarTop, "Clearing it makes it missed again.")
  }

  @Test
  fun atLargeFontScalesTheMissedSheetsFootStaysInPlaceWhileItsContentScrolls() =
    atEachLargeFontScale(missedMedicationName = LONG_MEDICATION_NAME) { navigationBarTop ->
      onNodeWithText("$LONG_MEDICATION_NAME 10 mg").performClick()
      waitUntilExactlyOneExists(hasText("Mark as taken"), WINDOW_UPDATE_TIMEOUT_MS)
      onNodeWithText("Any time from its day until now.").assertIsNotDisplayed()
      assertWholeAbove(navigationBarTop, "Mark as taken")
      val positionAsTheSheetOpens = positionOnScreen("Mark as taken")

      onNodeWithText("Any time from its day until now.").performScrollTo().assertIsDisplayed()
      assertWholeAbove(navigationBarTop, "Mark as taken")
      assertEquals(positionAsTheSheetOpens, positionOnScreen("Mark as taken"))
    }

  private fun atEachLargeFontScale(
    missedMedicationName: String = "Examplin",
    verify: ComposeUiTest.(navigationBarTop: Int) -> Unit,
  ) {
    listOf(1.5f, 2f).forEach { fontScale ->
      runEmptyComposeUiTest {
        val fixture = createPopulatedFixture(missedMedicationName)
        try {
          val viewModel = fixture.createViewModel()
          viewModel.selectDate(LocalDate(2026, 12, 8))
          ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            mountHistoryScreenAndItsWindows(scenario, viewModel, fontScale)
            waitUntilExactlyOneExists(hasText("Tuesday 8 December"), WINDOW_UPDATE_TIMEOUT_MS)
            verify(navigationBarTop(scenario))
          }
        } finally {
          fixture.close()
        }
      }
    }
  }

  private fun mountHistoryScreenAndItsWindows(
    scenario: ActivityScenario<MainActivity>,
    viewModel: HistoryViewModel,
    fontScale: Float,
  ) {
    scenario.onActivity { activity ->
      val scaledContext = ContextThemeWrapper(activity, activity.theme).apply {
        applyOverrideConfiguration(Configuration().also { it.fontScale = fontScale })
      }
      val view = ComposeView(scaledContext).apply {
        setContent { TabsTheme { HistoryScreen(onBack = {}, viewModel = viewModel) } }
      }
      activity.setContentView(view)
    }
  }

  private fun navigationBarTop(scenario: ActivityScenario<MainActivity>): Int {
    var top = 0
    scenario.onActivity { activity ->
      val window = activity.window.decorView
      val insets = checkNotNull(ViewCompat.getRootWindowInsets(window))
      top = window.height - insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
    }
    return top
  }

  private fun ComposeUiTest.assertWholeAbove(navigationBarTop: Int, text: String) {
    val node = onNodeWithText(text).fetchSemanticsNode()
    val bottom = node.positionOnScreen.y + node.size.height
    assertEquals("Visible height of \"$text\"", node.size.height.toFloat(), node.boundsInRoot.height)
    assertTrue("\"$text\" ends at $bottom, the navigation bar starts at $navigationBarTop", bottom <= navigationBarTop)
  }

  private fun ComposeUiTest.positionOnScreen(text: String): Offset =
    onNodeWithText(text).fetchSemanticsNode().positionOnScreen

  private fun mountHistoryScreen(
    scenario: ActivityScenario<MainActivity>,
    viewModel: HistoryViewModel,
    darkTheme: () -> Boolean,
    fontScale: () -> Float,
  ) {
    scenario.onActivity { activity ->
      activity.setContent {
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = fontScale())) {
          TabsTheme(darkTheme = darkTheme()) {
            HistoryScreen(
              onBack = {},
              viewModel = viewModel,
            )
          }
        }
      }
    }
  }

  private fun createBaseFixture(initialNow: Instant): Fixture {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val db = Room.inMemoryDatabaseBuilder<TabsDatabase>(context)
      .setDriver(BundledSQLiteDriver())
      .build()
    val clock = MutableClock(initialNow)
    val scheduler = object : ReminderScheduler {
      override val exactAlarmsAllowed: Boolean = true
      override suspend fun reschedule() = Unit
    }
    val timeZoneProvider = TimeZoneProvider { utc }
    val tx = RoomTransactionRunner(db)
    val versioning = ScheduleVersioning(db.scheduleDao())
    val schedules = ScheduleRepository(
      db.scheduleDao(),
      versioning,
      db.medicationDao(),
      tx,
      scheduler,
      clock,
      timeZoneProvider,
    )
    val medications =
      MedicationRepository(db.medicationDao(), db.stockDao(), versioning, db.intakeDao(), tx, scheduler, clock)
    val intakes = IntakeRepository(tx, db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
    val unscheduled = UnscheduledIntakeRepository(db.intakeDao(), db.medicationDao(), tx, clock, timeZoneProvider)
    val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
    val history = History(doses, medications, intakes, unscheduled, clock, timeZoneProvider)
    return Fixture(db, history, medications, schedules, intakes, unscheduled, doses, clock, timeZoneProvider)
  }

  private fun createPopulatedFixture(missedMedicationName: String = "Examplin"): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-01T06:00:00Z"))
    runBlocking {
      val seeded = seedMedications(fixture.medications, fixture.schedules, missedMedicationName)
      seedIntakes(
        seeded,
        fixture.doses,
        fixture.medications,
        fixture.schedules,
        fixture.intakes,
        fixture.unscheduled,
        fixture.clock,
      )
    }
    return fixture
  }

  private fun createEmptyDayAndSinglePeriodFixture(): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-01T06:00:00Z"))
    runBlocking {
      val examplin = fixture.medications.add(
        Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
      )
      fixture.schedules.add(
        medicationId = examplin.id,
        times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
        dayPattern = DayPattern.EveryNDays(2),
        startDate = LocalDate(2026, 12, 1),
        endDate = LocalDate(2026, 12, 3),
      )
      val veltorin = fixture.medications.add(
        Medication(name = "Veltorin", strength = "5 mg", form = MedicationForm.Tablet, unit = "tablet"),
      )
      fixture.clock.current = Instant.parse("2026-12-15T13:05:00Z")
      fixture.schedules.add(
        medicationId = veltorin.id,
        times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 12, 15),
      )
    }
    return fixture
  }

  private fun createAsNeededOnlyFixture(): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-15T13:05:00Z"))
    runBlocking {
      fixture.medications.add(
        Medication(
          name = "Samplex",
          strength = "200 mg",
          form = MedicationForm.Tablet,
          unit = "tablet",
          isAsNeeded = true,
        ),
      )
    }
    return fixture
  }

  private suspend fun seedMedications(
    medications: MedicationRepository,
    schedules: ScheduleRepository,
    missedMedicationName: String,
  ): SeededMedications {
    val demoxil = medications.add(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = demoxil.id,
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val examplin = medications.add(
      Medication(name = missedMedicationName, strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val placebrin = medications.add(
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = placebrin.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val testorin = medications.add(
      Medication(name = "Testorin", strength = "20 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = testorin.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 8),
    )
    val samplex = medications.add(
      Medication(
        name = "Samplex",
        strength = "200 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )
    return SeededMedications(demoxil.id, examplin.id, placebrin.id, testorin.id, samplex.id)
  }

  @Suppress("LongParameterList")
  private suspend fun seedIntakes(
    seeded: SeededMedications,
    doses: Doses,
    medications: MedicationRepository,
    schedules: ScheduleRepository,
    intakes: IntakeRepository,
    unscheduled: UnscheduledIntakeRepository,
    clock: MutableClock,
  ) {
    val start = LocalDate(2026, 12, 1)
    for (offset in 0..13) {
      val day = start.plus(offset, DateTimeUnit.DAY)
      clock.current = Instant.parse("${day}T13:10:00Z")
      val dayDoses = doses.forDate(day, utc)
      val demoxilDose = dayDoses.first { it.dose.medication.id == seeded.demoxilId }
      if (day == LocalDate(2026, 12, 4)) {
        intakes.record(
          Intake.Skipped(medicationId = seeded.demoxilId, dose = demoxilDose.dose.ref, skippedAt = clock.current),
        )
      } else {
        intakes.recordTakenForDose(
          demoxilDose.dose.ref, seeded.demoxilId, Amount.parse("1"), clock.current, clock.current,
        )
      }
      val examplinDose = dayDoses.first { it.dose.medication.id == seeded.examplinId }
      if (day != LocalDate(2026, 12, 8)) {
        clock.current = Instant.parse("${day}T08:03:00Z")
        intakes.recordTakenForDose(
          examplinDose.dose.ref, seeded.examplinId, Amount.parse("1"), clock.current, clock.current,
        )
      }
    }

    clock.current = Instant.parse("2026-12-08T11:15:00Z")
    unscheduled.record(seeded.samplexId, UnscheduledIntakeEntry(Amount.parse("2"), clock.current, clock.current, utc))

    clock.current = Instant.parse("2026-12-08T21:04:00Z")
    val dec8Doses = doses.forDate(LocalDate(2026, 12, 8), utc)
    val placebrinDec8 = dec8Doses.first { it.dose.medication.id == seeded.placebrinId }
    intakes.recordTakenForDose(
      placebrinDec8.dose.ref, seeded.placebrinId, Amount.parse("0.5"), clock.current, clock.current,
    )
    val testorinDec8 = dec8Doses.first { it.dose.medication.id == seeded.testorinId }
    intakes.record(
      Intake.Skipped(medicationId = seeded.testorinId, dose = testorinDec8.dose.ref, skippedAt = clock.current),
    )

    clock.current = Instant.parse("2026-12-09T09:00:00Z")
    medications.archive(seeded.placebrinId)

    val fresh = medications.add(
      Medication(name = "Veltorin", strength = "5 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.current = Instant.parse("2026-12-15T13:05:00Z")
    schedules.add(
      medicationId = fresh.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )
  }

  private fun averageBodyLuminance(): Double {
    val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    try {
      val startX = bitmap.width / 10
      val endX = bitmap.width - startX
      val startY = bitmap.height / 4
      val endY = (bitmap.height * 3) / 4
      var sum = 0.0
      var count = 0
      var y = startY
      while (y < endY) {
        var x = startX
        while (x < endX) {
          val pixel = bitmap.getPixel(x, y)
          sum += LUMINANCE_RED * Color.red(pixel) +
            LUMINANCE_GREEN * Color.green(pixel) +
            LUMINANCE_BLUE * Color.blue(pixel)
          count += 1
          x += PIXEL_SAMPLE_STEP
        }
        y += PIXEL_SAMPLE_STEP
      }
      return if (count == 0) 0.0 else sum / count
    } finally {
      bitmap.recycle()
    }
  }

  private fun ComposeUiTest.textHeight(text: String): Float =
    onNodeWithText(text).fetchSemanticsNode().boundsInRoot.height

  private data class SeededMedications(
    val demoxilId: Long,
    val examplinId: Long,
    val placebrinId: Long,
    val testorinId: Long,
    val samplexId: Long,
  )

  private class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
  }

  @Suppress("LongParameterList")
  private class Fixture(
    private val db: TabsDatabase,
    val history: History,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val unscheduled: UnscheduledIntakeRepository,
    val doses: Doses,
    val clock: MutableClock,
    private val timeZoneProvider: TimeZoneProvider,
  ) {
    fun createViewModel(): HistoryViewModel = HistoryViewModel(
      history = history,
      medicationRepository = medications,
      scheduleRepository = schedules,
      intakeRepository = intakes,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
    )

    fun close() {
      db.close()
    }
  }

  private companion object {
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
    val LONG_MEDICATION_NAME = List(40) { "Examplin" }.joinToString(" ")
    const val PIXEL_SAMPLE_STEP = 40
    const val LIGHT_LUMINANCE_MIN = 180.0
    const val DARK_LUMINANCE_MAX = 80.0
    const val MIN_THEME_LUMINANCE_DELTA = 100.0
    const val LUMINANCE_RED = 0.299
    const val LUMINANCE_GREEN = 0.587
    const val LUMINANCE_BLUE = 0.114
  }
}
