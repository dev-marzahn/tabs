package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.runBlocking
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

  private fun withFixture(
    now: Instant,
    block: suspend Fixture.() -> Unit,
  ) = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(now)
      val scheduler = FakeReminderScheduler()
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
      val medications = MedicationRepository(db.medicationDao(), versioning, db.intakeDao(), tx, scheduler, clock)
      val intakes = IntakeRepository(db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
      val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
      Fixture(clock, medications, schedules, intakes, doses).block()
    } finally {
      db.close()
    }
  }

  private fun at(hour: Int, minute: Int = 0): Instant =
    Instant.parse("2026-03-10T${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}:00Z")

  private fun time(hour: Int) = ScheduleTime(LocalTime(hour, 0), Amount.parse("1"))

  private suspend fun Fixture.addExamplin(vararg hours: Int): Pair<Medication, Schedule> {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = hours.map(::time),
      dayPattern = DayPattern.Daily,
      startDate = day,
    )
    return med to schedule
  }

  private suspend fun Fixture.editToHours(schedule: Schedule, vararg hours: Int): Schedule =
    schedules.edit(
      scheduleId = schedule.id,
      times = hours.map(::time),
      dayPattern = DayPattern.Daily,
      startDate = day,
    )

  @Test
  fun earlyAnsweredDoseKeptAtSameTimeByEditIsNotDueAgainAnywhere() = withFixture(now = at(7, 40)) {
    val (med, original) = addExamplin(8)
    val early = doses.forDate(day, utc).single().dose
    intakes.recordTakenForDose(dose = early.ref, medicationId = med.id, amount = early.amount, takenAt = at(7, 40))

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
  fun earlyAnsweredDoseKeptByEditLeavesNoNextDoseForTheDayWhenNothingElseIsLeft() = withFixture(now = at(7, 40)) {
    val (med, original) = addExamplin(8)
    val early = doses.forDate(day, utc).single().dose
    intakes.recordTakenForDose(dose = early.ref, medicationId = med.id, amount = early.amount, takenAt = at(7, 40))

    clock.current = at(7, 50)
    editToHours(original, 8)

    assertNull(doses.nextReminder(from = at(7, 50), timeZone = utc)?.takeIf { it.dueAt.date == day })
    assertNull(doses.nextDoseFor(med.id, from = at(7, 50), timeZone = utc)?.takeIf { it.fireAt < at(23) })
  }

  @Test
  fun dueDoseKeepsTimeAmountAndMissedAtAfterEditAndCanStillBeRecorded() = withFixture(now = at(7)) {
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
    intakes.recordTakenForDose(dose = due.ref, medicationId = med.id, amount = due.amount, takenAt = at(8, 10))
    assertEquals(emptyList(), stillDueAt(at(8, 10)))
    assertNull(doses.nextMissedAt(from = at(8, 10), timeZone = utc))
  }

  @Test
  fun dueDoseBecomesMissedAtOldMissedAtAfterTwoEdits() = withFixture(now = at(7)) {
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

  private suspend fun Fixture.stillDueAt(instant: Instant) =
    doses.forDate(day, utc)
      .filter { it.intake == null && it.dose.fireAt <= instant && instant < it.dose.missedAt }
      .map { it.dose }

  private class Fixture(
    val clock: FakeClock,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
  )
}
