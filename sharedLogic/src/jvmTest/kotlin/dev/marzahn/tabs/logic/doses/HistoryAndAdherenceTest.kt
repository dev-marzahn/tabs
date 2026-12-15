package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class HistoryAndAdherenceTest {
  private val utc = TimeZone.UTC

  private fun withFixture(
    now: Instant = Instant.parse("2026-05-01T06:00:00Z"),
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
      val unscheduled = UnscheduledIntakeRepository(db.intakeDao(), db.medicationDao(), tx, clock, timeZoneProvider)
      val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
      val history = History(doses, medications, schedules, intakes, unscheduled, clock, timeZoneProvider)
      Fixture(clock, medications, schedules, intakes, unscheduled, doses, history).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun earliestDateReturnsNullWhenEmptyAndTracksFirstDoseOrUnscheduledIntake() = withFixture(
    now = Instant.parse("2026-05-10T10:00:00Z"),
  ) {
    assertNull(history.earliestDate(utc))

    val futureMed = medications.add(Medication(name = "Future", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = futureMed.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 15),
    )
    assertNull(history.earliestDate(utc))

    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    unscheduled.record(samplex.id, Amount.parse("1"), Instant.parse("2026-05-10T09:00:00Z"))
    assertEquals(LocalDate(2026, 5, 10), history.earliestDate(utc))
  }

  @Test
  fun adherenceCountsTakenOutOfTakenSkippedMissedExcludesDueUpcomingArchivedAndAsNeeded() = withFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val examplin = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val archivedMed = medications.add(Medication(name = "ArchivedMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = archivedMed.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    val day1 = LocalDate(2026, 5, 1)
    for (offset in 0..4) {
      val day = day1.plus(offset, DateTimeUnit.DAY)
      clock.current = Instant.parse("${day}T08:05:00Z")
      val dose = doses.forDate(day, utc).first { it.dose.medication.id == examplin.id }
      intakes.recordTakenForDose(dose.dose.ref, examplin.id, Amount.parse("1"), clock.current)
    }
    clock.current = Instant.parse("2026-05-06T08:05:00Z")
    val day6Dose = doses.forDate(LocalDate(2026, 5, 6), utc).first { it.dose.medication.id == examplin.id }
    intakes.record(Intake.Skipped(medicationId = examplin.id, dose = day6Dose.dose.ref, skippedAt = clock.current))
    unscheduled.record(samplex.id, Amount.parse("2"), Instant.parse("2026-05-06T07:30:00Z"))
    medications.archive(archivedMed.id)

    clock.current = Instant.parse("2026-05-08T09:00:00Z")
    val adherence7 = history.adherence(days = 7, now = clock.current, timeZone = utc)
    assertEquals(listOf("Examplin"), adherence7.map { it.medication.name })
    val stats = adherence7.single()
    assertEquals(4, stats.taken)
    assertEquals(6, stats.countable)

    val day7Dose = doses.forDate(LocalDate(2026, 5, 7), utc).single()
    assertEquals(DoseState.Missed, day7Dose.stateAt(clock.current))
    intakes.recordTakenForDose(
      dose = day7Dose.dose.ref,
      medicationId = examplin.id,
      amount = Amount.parse("1"),
      takenAt = Instant.parse("2026-05-07T09:30:00Z"),
    )
    val afterLateMark = history.adherence(days = 7, now = clock.current, timeZone = utc).single()
    assertEquals(5, afterLateMark.taken)
    assertEquals(6, afterLateMark.countable)
  }

  @Test
  fun adherenceReportsZeroCountableWhenOnlyUpcomingOrDueDosesExist() = withFixture(
    now = Instant.parse("2026-05-10T07:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Fresh", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 10),
    )

    val stats = history.adherence(days = 7, now = clock.current, timeZone = utc).single()
    assertEquals(0, stats.taken)
    assertEquals(0, stats.countable)
    assertTrue(history.dayLog(LocalDate(2026, 5, 10), utc).doses.size == 1)
  }

  private class Fixture(
    val clock: FakeClock,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val unscheduled: UnscheduledIntakeRepository,
    val doses: Doses,
    val history: History,
  )
}
