package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.bothRequiredAndDenied
import dev.marzahn.tabs.ui.snooze.DoseMissedSoon
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class DoseSheetSnoozeTest {
  private val utc = TimeZone.UTC
  private val today = LocalDate(2026, 12, 15)
  private val tomorrow = LocalDate(2026, 12, 16)
  private val eight = LocalTime(8, 0)
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun snoozeOnTheSheetSnoozesEveryDueDoseOfThatTimeAndAnswersNone() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")

    val offered = assertNotNull(sheet(viewModel)?.snooze)
    assertEquals(2, offered.dueCount)
    viewModel.doseSheet.confirmSnooze(offered.request)
    testScope.runCurrent()

    assertNull(sheet(viewModel))
    assertEquals(listOf(LocalDateTime(today, eight)), snooze.reminderSnooze.snoozedTimes)
    assertEquals(
      SnoozeResult.Snoozed(LocalTime(8, 42), 2, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.unreadResult,
    )
    assertEquals(emptyList(), intakes.getForScheduledRange(today))
    assertEquals(listOf(DoseDisplayState.Due, DoseDisplayState.Due), rows(viewModel).map { it.state })
  }

  @Test
  fun aSecondTapOnAnyButtonDoesNothing() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")
    val offered = assertNotNull(sheet(viewModel)?.snooze)

    viewModel.doseSheet.confirmSnooze(offered.request)
    viewModel.doseSheet.confirmSnooze(offered.request)
    viewModel.doseSheet.confirmTake()
    viewModel.doseSheet.confirmSkip()
    testScope.runCurrent()

    assertEquals(1, snooze.reminderSnooze.snoozedTimes.size)
    assertEquals(emptyList(), intakes.getForScheduledRange(today))
  }

  @Test
  fun aFailureIsForgottenWhileTheNextSnoozeIsStillRunning() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = createViewModel()
    snooze.reminderSnooze.failure = IllegalStateException()
    tapSnooze(viewModel, "Examplin")
    assertEquals(SnoozeResult.Failed(alreadyMissed = emptyList()), snooze.unreadResult)

    val holdUp = Job()
    snooze.reminderSnooze.failure = null
    snooze.reminderSnooze.heldUpBy = holdUp
    tapSnooze(viewModel, "Examplin")
    assertNull(snooze.unreadResult)

    holdUp.complete()
    testScope.runCurrent()
    assertEquals(
      SnoozeResult.Snoozed(LocalTime(8, 42), 1, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.unreadResult,
    )
  }

  @Test
  fun aSnoozeStillWaitingWhenTheDataIsReplacedDoesNothingToTheRestoredData() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = createViewModel()
    val holdUp = Job()
    snooze.reminderSnooze.heldUpBy = holdUp
    tapSnooze(viewModel, "Examplin")

    screenWrites.onDataReplaced(restoreId = 1)
    viewModelStore.clear()
    screenWrites.onlyRestoredDataIsOnScreen(restoreId = 1)
    holdUp.complete()
    testScope.runCurrent()

    assertEquals(emptyList(), snooze.reminderSnooze.snoozedTimes)
    assertNull(snooze.unreadResult)
  }

  @Test
  fun aDoseNotDueYetHasNoSnooze()= sheetTest(LocalTime(7, 59)) {
    addDailyMed("Examplin", times(eight))
    assertNoSnooze()
  }

  @Test
  fun anAnsweredDoseHasNoSnoozeWhileAnotherOfItsTimeIsStillDue() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight))
    skipDoseOf("Examplin")
    assertNoSnooze()
  }

  @Test
  fun aMissedDoseHasNoSnoozeWhileAnotherOfItsTimeIsStillDue() = sheetTest(LocalTime(9, 0)) {
    addDailyMed("Examplin", times(eight, LocalTime(9, 0)))
    addDailyMed("Demoxil", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin", LocalDateTime(today, eight))
    assertNull(assertNotNull(sheet(viewModel)).snooze)
  }

  @Test
  fun snoozeIsNotOfferedWhileNotificationsAreOff() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)
    openSheet(viewModel, "Examplin")
    assertNull(assertNotNull(sheet(viewModel)).snooze)

    permissions.state = permissions.state.copy(notificationsGranted = true)
    viewModel.onForeground()
    testScope.runCurrent()

    assertNotNull(sheet(viewModel)?.snooze)
  }

  @Test
  fun snoozeIsOfferedUntilHalfAnHourBeforeTheLastDoseIsMissed() = sheetTest(LocalTime(8, 29)) {
    addDailyMed("Examplin", times(eight, LocalTime(9, 0)))
    addDailyMed("Demoxil", times(eight, LocalTime(8, 40)))
    val viewModel = createViewModel()
    openSheet(viewModel, "Demoxil")
    assertNotNull(sheet(viewModel)?.snooze)

    clock.now = at(LocalTime(8, 30))
    viewModel.onForeground()
    testScope.runCurrent()

    assertNull(assertNotNull(sheet(viewModel)).snooze)
  }

  @Test
  fun betweenChecksTheOfferAndItsCountStayAsTheyWere() = sheetTest(LocalTime(8, 29)) {
    addDailyMed("Examplin", times(eight, LocalTime(9, 0)))
    addDailyMed("Demoxil", times(eight, LocalTime(9, 0)))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")

    skipDoseOf("Demoxil")
    minutePasses(LocalDateTime(today, LocalTime(8, 31)))
    assertEquals(2, sheet(viewModel)?.snooze?.dueCount)

    tapSnoozeOnOpenSheet(viewModel)
    assertEquals(
      SnoozeResult.TooLate(listOf(DoseMissedSoon("Examplin 10 mg", LocalTime(9, 0))), alreadyMissed = emptyList()),
      snooze.unreadResult,
    )
  }

  @Test
  fun comingToTheFrontCountsTheDosesAgain() = sheetTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")
    skipDoseOf("Demoxil")

    viewModel.onForeground()
    testScope.runCurrent()

    assertEquals(1, sheet(viewModel)?.snooze?.dueCount)
  }

  @Test
  fun aDoseMissedWhileTheSheetWasOpenIsNamedAlsoAfterComingToTheFront() = sheetTest(LocalTime(8, 39)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight, LocalTime(8, 40)))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")

    minutePasses(LocalDateTime(today, LocalTime(8, 40)))
    viewModel.onForeground()
    testScope.runCurrent()
    assertEquals(1, sheet(viewModel)?.snooze?.dueCount)

    tapSnoozeOnOpenSheet(viewModel)
    assertEquals(
      SnoozeResult.Snoozed(LocalTime(9, 10), 1, missedBefore = emptyList(), listOf("Demoxil 10 mg")),
      snooze.unreadResult,
    )
  }

  @Test
  fun aDoseMissedBeforeTheSheetOpenedIsNotNamed() = sheetTest(LocalTime(8, 41)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight, LocalTime(8, 40)))
    val viewModel = createViewModel()

    tapSnooze(viewModel, "Examplin")

    assertEquals(
      SnoozeResult.Snoozed(LocalTime(9, 11), 1, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.unreadResult,
    )
  }

  @Test
  fun snoozeGoesWithinAMinuteOfTheSheetsOwnDoseBecomingMissed() = sheetTest(LocalTime(8, 5)) {
    addDailyMed("Examplin", times(eight, LocalTime(8, 40)))
    addDailyMed("Demoxil", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")
    assertNotNull(sheet(viewModel)?.snooze)

    minutePasses(LocalDateTime(today, LocalTime(8, 40)))

    assertNull(assertNotNull(sheet(viewModel)).snooze)
  }

  @Test
  fun snoozeGoesWithinAMinuteOfTheSheetsOwnDoseBeingAnsweredElsewhere() = sheetTest(LocalTime(8, 5)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight))
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")

    skipDoseOf("Examplin")
    minutePasses(LocalDateTime(today, LocalTime(8, 6)))

    assertNull(assertNotNull(sheet(viewModel)).snooze)
  }

  @Test
  fun yesterdaysDoseStillDueIsSnoozedForItsOwnDate() = yesterdaySheetTest { viewModel ->
    assertEquals(2, sheet(viewModel)?.snooze?.dueCount)

    tapSnoozeOnOpenSheet(viewModel)

    assertEquals(listOf(LocalDateTime(today, LocalTime(22, 0))), snooze.reminderSnooze.snoozedTimes)
  }

  @Test
  fun snoozeGoesWithinAMinuteOfYesterdaysDoseBecomingMissed() = yesterdaySheetTest { viewModel ->
    minutePasses(LocalDateTime(tomorrow, eight))
    assertNull(sheet(viewModel)?.snooze)
  }

  @Test
  fun snoozeGoesWithinAMinuteOfYesterdaysDoseBeingAnsweredElsewhere() = yesterdaySheetTest { viewModel ->
    val dose = doses.statusesAt(LocalDateTime(today, LocalTime(22, 0)).toInstant(utc), utc)
      .single { it.dose.medication.name == "Examplin" }.dose
    intakes.record(Intake.Skipped(medicationId = dose.medication.id, dose = dose.ref, skippedAt = clock.now))
    minutePasses(LocalDateTime(tomorrow, LocalTime(0, 6)))
    assertNull(sheet(viewModel)?.snooze)
  }

  private fun yesterdaySheetTest(block: suspend HomeTestHarness.(HomeViewModel) -> Unit) =
    sheetTest(LocalDateTime(tomorrow, LocalTime(0, 5))) {
      val late = LocalTime(22, 0)
      addDailyMed("Examplin", times(eight, late))
      addDailyMed("Demoxil", times(LocalTime(9, 0), late))
      val viewModel = createViewModel()
      openSheet(viewModel, "Examplin", LocalDateTime(today, late))
      block(viewModel)
    }

  private fun HomeTestHarness.assertNoSnooze() {
    val viewModel = createViewModel()
    openSheet(viewModel, "Examplin")
    assertNull(assertNotNull(sheet(viewModel)).snooze)
  }

  private fun HomeTestHarness.openSheet(
    viewModel: HomeViewModel,
    name: String,
    dueAt: LocalDateTime = LocalDateTime(today, eight),
  ) {
    viewModel.doseSheet.open(
      rows(viewModel).single { it.dose.medication.name == name && it.dose.scheduledAt == dueAt },
    )
    testScope.runCurrent()
  }

  private fun HomeTestHarness.tapSnooze(viewModel: HomeViewModel, name: String) {
    openSheet(viewModel, name)
    tapSnoozeOnOpenSheet(viewModel)
  }

  private fun HomeTestHarness.tapSnoozeOnOpenSheet(viewModel: HomeViewModel) {
    viewModel.doseSheet.confirmSnooze(assertNotNull(sheet(viewModel)?.snooze).request)
    testScope.runCurrent()
  }

  private fun HomeTestHarness.sheet(viewModel: HomeViewModel) = awaitContent(viewModel).doseSheet

  private fun HomeTestHarness.rows(viewModel: HomeViewModel) =
    (awaitContent(viewModel).body as HomeBody.Schedule).groups.flatMap { it.doses }

  private suspend fun HomeTestHarness.skipDoseOf(name: String) {
    val dose = doses.statusesAt(at(eight), utc).single { it.dose.medication.name == name }.dose
    intakes.record(Intake.Skipped(medicationId = dose.medication.id, dose = dose.ref, skippedAt = clock.now))
  }

  private fun HomeTestHarness.minutePasses(now: LocalDateTime) {
    clock.now = now.toInstant(utc)
    testScope.advanceTimeBy(1.minutes)
    testScope.runCurrent()
  }

  private fun times(vararg times: LocalTime) = times.map { ScheduleTime(it, Amount.parse("1")) }

  private fun at(time: LocalTime) = LocalDateTime(today, time).toInstant(utc)

  private fun sheetTest(now: LocalTime, block: suspend HomeTestHarness.() -> Unit) =
    sheetTest(LocalDateTime(today, now), block)

  private fun sheetTest(now: LocalDateTime, block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(testDispatcher, now.toInstant(utc), utc, block)
}
