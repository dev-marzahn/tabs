package dev.marzahn.tabs.ui.dose

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.firstrun.allGranted
import dev.marzahn.tabs.ui.firstrun.bothRequiredAndDenied
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.home.runHomeTest
import dev.marzahn.tabs.ui.snooze.DoseMissedSoon
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DoseAnswerSnoozeTest {
  private val utc = TimeZone.UTC
  private val today = LocalDate(2026, 12, 15)
  private val eight = LocalTime(8, 0)
  private val dueAt = LocalDateTime(today, eight)
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun snoozeLeavesTheAnswerGivenAndTodaySaysWhenTheReminderComesBack() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight))
    val viewModel = openScreen()
    viewModel.onTake(doseOf("Examplin"))
    testScope.runCurrent()

    viewModel.onSnooze()
    testScope.runCurrent()

    assertEquals(SnoozeStep.SaidOnToday, viewModel.uiState.value.snooze)
    assertEquals(listOf(dueAt), snooze.reminderSnooze.snoozedTimes)
    assertEquals(
      SnoozeResult.Snoozed(LocalTime(8, 42), 1, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.unreadResult,
    )
    assertEquals(doseOf("Examplin"), assertIs<Intake.Taken>(intakes.getAll().single()).dose)
  }

  @Test
  fun aSecondTapOnAnyButtonDoesNothing() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = openScreen()
    val dose = doseOf("Examplin")
    val holdUp = Job()
    snooze.reminderSnooze.heldUpBy = holdUp
    viewModel.onSnooze()

    fun tapEveryButton() {
      viewModel.onSnooze()
      viewModel.onTakeAll()
      viewModel.onTake(dose)
      viewModel.onSkip(dose)
      viewModel.onTimePickerChange(open = true)
      viewModel.onEditAmount(dose)
      testScope.runCurrent()
    }
    tapEveryButton()
    holdUp.complete()
    testScope.runCurrent()
    tapEveryButton()

    assertEquals(listOf(dueAt), snooze.reminderSnooze.snoozedTimes)
    assertEquals(emptyList(), intakes.getAll())
    assertNull(active(viewModel).openDialog)
  }

  @Test
  fun aFailureStaysOnTheScreenAndSnoozeCanBeTappedAgain() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = openScreen()
    snooze.reminderSnooze.failure = IllegalStateException()

    viewModel.onSnooze()
    testScope.runCurrent()

    assertEquals(SnoozeStep.Idle, viewModel.uiState.value.snooze)
    assertEquals(SnoozeResult.Failed(alreadyMissed = emptyList()), snooze.unreadResult)
    assertEquals(1, active(viewModel).remainingCount)
    assertEquals(emptyList(), intakes.getAll())

    val holdUp = Job()
    snooze.reminderSnooze.failure = null
    snooze.reminderSnooze.heldUpBy = holdUp
    viewModel.onSnooze()
    testScope.runCurrent()
    assertNull(snooze.unreadResult)
    holdUp.complete()
    testScope.runCurrent()
    assertIs<SnoozeResult.Snoozed>(snooze.unreadResult)
  }

  @Test
  fun anAnswerThatCouldNotBeSavedIsSaidBeforeASnoozeGoesToToday() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = openScreen()
    intakeDao.writeFailure = IllegalStateException("disk full")

    viewModel.onTake(doseOf("Examplin"))
    viewModel.onSnooze()
    testScope.runCurrent()

    assertIs<SnoozeResult.Snoozed>(snooze.unreadResult)
    val errorId = assertNotNull(viewModel.uiState.value.writeErrorId)
    assertFalse(viewModel.uiState.value.goesToToday)

    viewModel.onDismissWriteError(errorId)
    testScope.runCurrent()
    assertTrue(viewModel.uiState.value.goesToToday)
  }

  @Test
  fun aFailureAfterTheScreenWasLeftIsSaidOnToday() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val viewModel = openScreen()
    val holdUp = Job()
    snooze.reminderSnooze.heldUpBy = holdUp
    snooze.reminderSnooze.failure = IllegalStateException()
    viewModel.onSnooze()
    testScope.runCurrent()

    viewModelStore.clear()
    holdUp.complete()
    testScope.runCurrent()

    assertEquals(SnoozeResult.Failed(alreadyMissed = emptyList()), snooze.unreadResult)
  }

  @Test
  fun tapsStillWaitingWhenTheDataIsReplacedDoNothingToTheRestoredData() {
    val waitingTaps = mapOf<String, DoseAnswerViewModel.(DoseRef) -> Unit>(
      "Take" to { onTake(it) },
      "Skip" to { onSkip(it) },
      "Take all" to { onTakeAll() },
      "Snooze" to { onSnooze() },
    )
    for ((name, tap) in waitingTaps) {
      answerTest(LocalTime(8, 12)) {
        addDailyMed("Examplin", times(eight))
        addDailyMed("Demoxil", times(eight))
        val viewModel = openScreen()
        val holdUp = Job()
        repositoryReminders.heldUpBy = holdUp
        viewModel.onTake(doseOf("Examplin"))
        viewModel.tap(doseOf("Demoxil"))
        testScope.runCurrent()
        val answeredBefore = intakes.getAll()
        assertEquals(1, answeredBefore.size, name)

        screenWrites.onDataReplaced(restoreId = 1)
        viewModelStore.clear()
        screenWrites.onlyRestoredDataIsOnScreen(restoreId = 1)
        holdUp.complete()
        testScope.runCurrent()

        assertEquals(answeredBefore, intakes.getAll(), name)
        assertEquals(emptyList(), snooze.reminderSnooze.snoozedTimes, name)
        assertNull(snooze.unreadResult, name)
      }
    }
  }

  @Test
  fun aTapAfterEveryDoseWasAnsweredFromTheNotificationShowsAllAnsweredAndNoMessage() =
    answerTest(LocalTime(8, 12)) {
      addDailyMed("Examplin", times(eight))
      val viewModel = openScreen()
      skipFromTheNotification("Examplin")

      viewModel.onSnooze()
      testScope.runCurrent()

      assertIs<DoseAnswerContentState.AllAnswered>(viewModel.uiState.value.content)
      assertEquals(SnoozeStep.Idle, viewModel.uiState.value.snooze)
      assertNull(snooze.unreadResult)
    }

  @Test
  fun dosesMissedBeforeAndAfterTheScreenOpenedAreNamed() = answerTest(LocalTime(8, 30)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight, LocalTime(8, 20)))
    addDailyMed("Placebrin", times(eight, LocalTime(8, 40)))
    addDailyMed("Samplin", times(eight, LocalTime(9, 0)))
    val viewModel = openScreen()

    clock.now = at(LocalTime(8, 45))
    viewModel.onSnooze()
    testScope.runCurrent()

    assertEquals(
      SnoozeResult.Snoozed(
        backAt = LocalTime(9, 15),
        dosesDueThen = 1,
        missedBefore = listOf(DoseMissedSoon("Samplin 10 mg", LocalTime(9, 0))),
        alreadyMissed = listOf("Demoxil 10 mg", "Placebrin 10 mg"),
      ),
      snooze.unreadResult,
    )
  }

  @Test
  fun snoozeIsNotOfferedWhileNotificationsAreOffAndComesWithThem() = answerTest(LocalTime(8, 12)) {
    addDailyMed("Examplin", times(eight))
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = openScreen(permissions)
    assertFalse(active(viewModel).isSnoozeOffered)

    permissions.state = allGranted()
    viewModel.onResume()
    testScope.runCurrent()

    assertTrue(active(viewModel).isSnoozeOffered)
  }

  @Test
  fun snoozeStaysBetweenChecksAndGoesInFrontHalfAnHourBeforeTheLastDoseIsMissed() = answerTest(LocalTime(8, 29)) {
    addDailyMed("Examplin", times(eight, LocalTime(9, 0)))
    val viewModel = openScreen()

    clock.now = at(LocalTime(8, 30))
    testScope.runCurrent()
    assertTrue(active(viewModel).isSnoozeOffered)

    viewModel.onResume()
    testScope.runCurrent()
    assertFalse(active(viewModel).isSnoozeOffered)
  }

  @Test
  fun snoozeGoesOnceTheOnlyDoseItWouldLastForIsAnswered() = answerTest(LocalTime(8, 35)) {
    addDailyMed("Examplin", times(eight))
    addDailyMed("Demoxil", times(eight, LocalTime(9, 0)))
    val viewModel = openScreen()
    assertTrue(active(viewModel).isSnoozeOffered)

    viewModel.onTake(doseOf("Examplin"))
    testScope.runCurrent()

    assertFalse(active(viewModel).isSnoozeOffered)
  }

  private fun HomeTestHarness.openScreen(
    permissions: ReminderPermissions = FakeReminderPermissions(allGranted()),
  ): DoseAnswerViewModel {
    val factory = viewModelFactory {
      initializer {
        DoseAnswerViewModel(
          dueAt = dueAt,
          doses = doses,
          intakeRepository = intakes,
          clock = clock,
          timeZoneProvider = TimeZoneProvider { timeZone },
          snooze = snooze.doseAnswerSnooze(permissions),
          screenWrites = screenWrites,
        )
      }
    }
    val viewModel = ViewModelProvider.create(viewModelStore, factory)[DoseAnswerViewModel::class]
    testScope.runCurrent()
    return viewModel
  }

  private fun active(viewModel: DoseAnswerViewModel) =
    assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)

  private suspend fun HomeTestHarness.doseOf(name: String): DoseRef =
    doses.statusesAt(at(eight), utc).single { it.dose.medication.name == name }.dose.ref

  private suspend fun HomeTestHarness.skipFromTheNotification(name: String) {
    val dose = doses.statusesAt(at(eight), utc).single { it.dose.medication.name == name }.dose
    intakes.record(Intake.Skipped(medicationId = dose.medication.id, dose = dose.ref, skippedAt = clock.now))
  }

  private fun times(vararg times: LocalTime) = times.map { ScheduleTime(it, Amount.parse("1")) }

  private fun at(time: LocalTime) = LocalDateTime(today, time).toInstant(utc)

  private fun answerTest(now: LocalTime, block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(testDispatcher, at(now), utc, block)
}
