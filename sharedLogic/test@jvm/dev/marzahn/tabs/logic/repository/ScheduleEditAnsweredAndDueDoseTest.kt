package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ScheduleEditAnsweredAndDueDoseTest {
  private val utc = TimeZone.UTC
  private val day = LocalDate(2026, 3, 10)

  private fun at(hour: Int, minute: Int = 0): Instant =
    Instant.parse("2026-03-10T${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}:00Z")

  private fun time(hour: Int) = ScheduleTime(LocalTime(hour, 0), Amount.parse("1"))

  private suspend fun LogicFixture.addExamplin(vararg hours: Int): Pair<Medication, Schedule> {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = hours.map(::time),
      dayPattern = DayPattern.Daily,
      startDate = day,
    )
    return med to schedule
  }

  private suspend fun LogicFixture.editToHours(schedule: Schedule, vararg hours: Int): Schedule =
    schedules.edit(
      scheduleId = schedule.id,
      times = hours.map(::time),
      dayPattern = DayPattern.Daily,
      startDate = day,
    )

  @Test
  fun earlyAnsweredDoseKeptAtSameTimeByEditIsNotDueAgainAnywhere() = withLogicFixture(now = at(7, 40)) {
    val (med, original) = addExamplin(8)
    val early = doses.forDate(day, utc).single().dose
    intakes.recordTakenForDose(
      dose = early.ref,
      medicationId = med.id,
      amount = early.amount,
      takenAt = at(7, 40),
      recordedAt = clock.current,
    )

    clock.current = at(7, 50)
    editToHours(original, 8, 18)

    val today = doses.forDate(day, utc)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(18, 0)), today.map { it.dose.scheduledAt.time })
    assertTrue(today[0].stateAt(clock.current) is DoseState.Taken)

    assertEquals(emptyList(), doses.dueAt(at(8), utc))
    assertEquals(at(18), doses.nextReminder(from = at(7, 50), timeZone = utc)?.fireAt)
    assertEquals(at(18), doses.nextDoseFor(med.id, from = at(7, 50), timeZone = utc)?.fireAt)
    assertEquals(
      listOf(LocalDateTime(LocalDate(2026, 3, 11), LocalTime(8, 0))),
      doses.nextDosePerMedicationAfter(date = day, from = at(7, 50), timeZone = utc).map { it.scheduledAt },
    )
  }

  @Test
  fun earlyAnsweredDoseKeptByEditLeavesNoNextDoseForTheDayWhenNothingElseIsLeft() = withLogicFixture(now = at(7, 40)) {
    val (med, original) = addExamplin(8)
    val early = doses.forDate(day, utc).single().dose
    intakes.recordTakenForDose(
      dose = early.ref,
      medicationId = med.id,
      amount = early.amount,
      takenAt = at(7, 40),
      recordedAt = clock.current,
    )

    clock.current = at(7, 50)
    editToHours(original, 8)

    assertNull(doses.nextReminder(from = at(7, 50), timeZone = utc)?.takeIf { it.dueAt.date == day })
    assertNull(doses.nextDoseFor(med.id, from = at(7, 50), timeZone = utc)?.takeIf { it.fireAt < at(23) })
  }

  @Test
  fun dueDoseKeepsTimeAmountAndMissedAtAfterEditAndCanStillBeRecorded() = withLogicFixture(now = at(7)) {
    val (med, original) = addExamplin(8, 20)
    clock.current = at(8, 5)
    editToHours(original, 9)

    val due = stillDueAt(at(8, 5)).single()
    assertEquals(LocalTime(8, 0), due.scheduledAt.time)
    assertEquals(Amount.parse("1"), due.amount)
    assertEquals(at(20), due.missedAt)
    assertEquals(at(20), doses.nextMissedAt(from = at(8, 5), timeZone = utc))
    assertEquals(at(9), doses.nextReminder(from = at(8, 5), timeZone = utc)?.fireAt)

    clock.current = at(8, 10)
    intakes.recordTakenForDose(
      dose = due.ref,
      medicationId = med.id,
      amount = due.amount,
      takenAt = at(8, 10),
      recordedAt = clock.current,
    )
    assertEquals(emptyList(), stillDueAt(at(8, 10)))
    assertNull(doses.nextMissedAt(from = at(8, 10), timeZone = utc))
  }

  @Test
  fun dueDoseBecomesMissedAtOldMissedAtAfterTwoEdits() = withLogicFixture(now = at(7)) {
    val (_, original) = addExamplin(8, 20)
    clock.current = at(8, 5)
    val second = editToHours(original, 9)
    clock.current = at(8, 10)
    editToHours(second, 10)

    val morning = doses.forDate(day, utc).first()
    assertEquals(LocalTime(8, 0), morning.dose.scheduledAt.time)
    assertEquals(DoseState.Due, morning.stateAt(at(8, 10)))
    assertEquals(DoseState.Missed, morning.stateAt(at(20)))
    assertEquals(listOf(morning.dose), stillDueAt(at(8, 10)))
  }

  private suspend fun LogicFixture.stillDueAt(instant: Instant) =
    doses.forDate(day, utc)
      .filter { it.isDueAt(instant) }
      .map { it.dose }
}
