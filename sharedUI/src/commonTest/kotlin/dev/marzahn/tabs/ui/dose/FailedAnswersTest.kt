package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.home.runHomeTest
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class FailedAnswersTest {
  private val startOfMinute = Instant.parse("2026-12-15T08:12:00Z")
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFailedAnswerIsDroppedOnceEachOfItsDosesHasANewerAnswer() = runWithHarness {
    val (examplin, demoxil) = dosesAtEight("Examplin", "Demoxil")
    failToTake(examplin, demoxil)

    skipFromTheNotification(examplin)
    assertEquals(1, unsaidCount())
    skipFromTheNotification(demoxil)

    assertEquals(0, unsaidCount())
  }

  @Test
  fun aFailedAnswerIsNotKeptWhenANewerOneWasSavedBeforeItFailed() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    val failure = failedAnswers.failureIfNotSaved(examplin.scheduledAt, listOf(examplin.ref), clock.now)

    skipFromTheNotification(examplin)
    failedAnswers.post(failure)

    assertEquals(0, unsaidCount())
  }

  @Test
  fun anAnswerSavedBeforeTheFailedOneDoesNotDropIt() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    skipFromTheNotification(examplin)

    failToTake(examplin)

    assertEquals(1, unsaidCount())
  }

  @Test
  fun anAnswerWhoseRemindersCouldNotBeSetIsStillSaid() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    val failure = failedAnswers.failureIfNotSaved(examplin.scheduledAt, listOf(examplin.ref), clock.now)

    intakes.record(
      Intake.Taken(
        medicationId = examplin.medication.id,
        dose = examplin.ref,
        takenAt = clock.now,
        amount = examplin.amount,
        recordedAt = clock.now,
      ),
    )
    failedAnswers.post(failure)

    assertEquals(1, unsaidCount())
  }

  @Test
  fun aFailedAnswerIsDroppedOnceARestoredBackupHasReplacedTheData() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    failToTake(examplin)
    assertEquals(1, unsaidCount())

    screenWrites.onDataReplaced(restoreId = 1)

    assertEquals(0, unsaidCount())
  }

  @Test
  fun aFailedAnswerGivenAgainIsKeptOnlyWhileItsScreenIsInFront() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    navigator.attach(mutableStateListOf(Home, DoseAnswer(examplin.scheduledAt)))
    failToTake(examplin)

    skipFromTheNotification(examplin)
    assertEquals(1, unsaidCount())
    navigator.replaceAll(Home)
    Snapshot.sendApplyNotifications()

    assertEquals(0, unsaidCount())
  }

  @Test
  fun aFailedReadDoesNotKeepAFailedAnswerThatWasGivenAgain() = runWithHarness {
    val (examplin) = dosesAtEight("Examplin")
    intakeDao.observeFailure = IllegalStateException("The database can't be read yet")
    failToTake(examplin)
    intakeDao.observeFailure = null

    skipFromTheNotification(examplin)
    testScope.advanceTimeBy(1.minutes)

    assertEquals(0, unsaidCount())
  }

  private fun runWithHarness(block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(testDispatcher, startOfMinute + 30.seconds, TimeZone.UTC, block)

  private suspend fun HomeTestHarness.dosesAtEight(vararg names: String): List<Dose> {
    val eight = ScheduleTime(LocalTime(8, 0), Amount.parse("1"))
    names.forEach { addDailyMed(it, listOf(eight)) }
    val due = doses.statusesAt(Instant.parse("2026-12-15T08:00:00Z"), TimeZone.UTC).map { it.dose }
    return names.map { name -> due.single { it.medication.name == name } }
  }

  private suspend fun HomeTestHarness.failToTake(vararg doses: Dose) {
    failedAnswers.post(
      failedAnswers.failureIfNotSaved(doses.first().scheduledAt, doses.map { it.ref }, answeredAt = clock.now),
    )
    testScope.runCurrent()
  }

  private suspend fun HomeTestHarness.skipFromTheNotification(dose: Dose) {
    intakes.record(Intake.Skipped(medicationId = dose.medication.id, dose = dose.ref, skippedAt = startOfMinute))
    testScope.runCurrent()
  }

  private fun HomeTestHarness.unsaidCount(): Int {
    testScope.runCurrent()
    return failedAnswers.unsaid.value.size
  }
}
