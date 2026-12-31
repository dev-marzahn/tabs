package dev.marzahn.tabs.ui.snooze

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.home.runHomeTest
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class InAppSnoozeTest {
  private val utc = TimeZone.UTC
  private val dueAt = LocalDateTime(LocalDate(2026, 12, 15), LocalTime(8, 0))
  private val placebrinMissedAtNine = DoseMissedSoon("Placebrin 10 mg", LocalTime(9, 0))

  @Test
  fun whenEveryDoseWasAnsweredSinceTheCheckNothingIsSnoozed() = snoozeTest(LocalTime(8, 12)) {
    addMedicationsDueAtEight()
    val request = requestForEveryDose()
    skipDosesOf("Examplin", "Samplin", "Placebrin")

    assertEquals(SnoozeResult.AlreadyAnswered(doseCount = 3), snooze.inAppSnooze.snooze(request))
    assertEquals(emptyList(), snooze.reminderSnooze.snoozedTimes)
  }

  @Test
  fun whenEveryUnansweredDoseIsMissedTheyAreNamedAndNothingIsSnoozed() = snoozeTest(LocalTime(8, 12)) {
    addMedicationsDueAtEight()
    val request = requestForEveryDose()
    skipDosesOf("Examplin")
    moveTo(LocalTime(9, 0))

    assertEquals(
      SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed = listOf("Placebrin 10 mg", "Samplin 10 mg")),
      snooze.inAppSnooze.snooze(request),
    )
    assertEquals(emptyList(), snooze.reminderSnooze.snoozedTimes)
  }

  @Test
  fun aFailureWithNoMissedDoseNamesNone() = snoozeTest(LocalTime(8, 12)) {
    addMedicationsDueAtEight()
    snooze.reminderSnooze.failure = IllegalStateException()

    assertEquals(SnoozeResult.Failed(alreadyMissed = emptyList()), snooze.inAppSnooze.snooze(requestForEveryDose()))
  }

  @Test
  fun aFailureNamesTheDosesThatAreMissed() = snoozeTest(LocalTime(8, 40)) {
    addMedicationsDueAtEight()
    snooze.reminderSnooze.failure = IllegalStateException()

    assertEquals(
      SnoozeResult.Failed(alreadyMissed = listOf("Samplin 10 mg")),
      snooze.inAppSnooze.snooze(requestForEveryDose()),
    )
  }

  @Test
  fun whenNoDoseIsStillDueAtTheEndTheResultSaysUntilWhenEachCanBeAnswered() = snoozeTest(LocalTime(8, 40)) {
    addMedicationsDueAtEight()
    val request = requestForEveryDose()
    skipDosesOf("Examplin")

    assertEquals(
      SnoozeResult.TooLate(stillDue = listOf(placebrinMissedAtNine), alreadyMissed = listOf("Samplin 10 mg")),
      snooze.inAppSnooze.snooze(request),
    )
  }

  @Test
  fun aSnoozeNamesTheDosesMissedBeforeItEndsAndThoseMissedAlready() = snoozeTest(LocalTime(8, 40)) {
    addMedicationsDueAtEight()

    assertEquals(
      SnoozeResult.Snoozed(
        backAt = LocalTime(9, 10),
        dosesDueThen = 1,
        missedBefore = listOf(placebrinMissedAtNine),
        alreadyMissed = listOf("Samplin 10 mg"),
      ),
      snooze.inAppSnooze.snooze(requestForEveryDose()),
    )
    assertEquals(listOf(dueAt), snooze.reminderSnooze.snoozedTimes)
  }

  @Test
  fun aDoseThatBecomesMissedTheMomentTheSnoozeEndsIsNotDueThen() = snoozeTest(LocalTime(8, 30)) {
    addDailyMed("Examplin", times(LocalTime(8, 0)))
    addDailyMed("Placebrin", times(LocalTime(8, 0), LocalTime(9, 0)))

    assertEquals(
      SnoozeResult.Snoozed(LocalTime(9, 0), 1, listOf(placebrinMissedAtNine), alreadyMissed = emptyList()),
      snooze.inAppSnooze.snooze(requestForEveryDose()),
    )
  }

  @Test
  fun whenEveryDoseIsStillDueAtTheEndOnlyTheTimeIsGiven() = snoozeTest(LocalTime(8, 5)) {
    addMedicationsDueAtEight()

    assertEquals(
      SnoozeResult.Snoozed(LocalTime(8, 35), 3, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.inAppSnooze.snooze(requestForEveryDose()),
    )
    assertEquals(emptyList(), intakes.getForScheduledRange(dueAt.date))
  }

  @Test
  fun aMissedDoseOutsideTheRequestIsNotNamed() = snoozeTest(LocalTime(8, 40)) {
    addDailyMed("Examplin", times(LocalTime(8, 0)))
    val request = requestForEveryDose()
    addDailyMed("Samplin", times(LocalTime(8, 0), LocalTime(8, 40)))

    assertEquals(
      SnoozeResult.Snoozed(LocalTime(9, 10), 1, missedBefore = emptyList(), alreadyMissed = emptyList()),
      snooze.inAppSnooze.snooze(request),
    )
  }

  private suspend fun HomeTestHarness.addMedicationsDueAtEight() {
    addDailyMed("Samplin", times(LocalTime(8, 0), LocalTime(8, 40)))
    addDailyMed("Placebrin", times(LocalTime(8, 0), LocalTime(9, 0)))
    addDailyMed("Examplin", times(LocalTime(8, 0)))
  }

  private fun times(vararg times: LocalTime) = times.map { ScheduleTime(it, Amount.parse("1")) }

  private suspend fun HomeTestHarness.dosesDueAtEight() = doses.statusesAt(dueAt.toInstant(utc), utc).map { it.dose }

  private suspend fun HomeTestHarness.requestForEveryDose() =
    SnoozeRequest(dueAt, unansweredWhenChecked = dosesDueAtEight().map { it.ref }.toSet())

  private suspend fun HomeTestHarness.skipDosesOf(vararg names: String) =
    dosesDueAtEight().filter { it.medication.name in names }.forEach {
      intakes.record(Intake.Skipped(medicationId = it.medication.id, dose = it.ref, skippedAt = clock.now))
    }

  private fun HomeTestHarness.moveTo(time: LocalTime) {
    clock.now = LocalDateTime(dueAt.date, time).toInstant(utc)
  }

  private fun snoozeTest(now: LocalTime, block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(StandardTestDispatcher(), LocalDateTime(dueAt.date, now).toInstant(utc), utc, block)
}
