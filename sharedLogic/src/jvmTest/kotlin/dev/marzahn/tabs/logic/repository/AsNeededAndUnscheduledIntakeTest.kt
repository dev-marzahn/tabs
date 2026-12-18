package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AsNeededAndUnscheduledIntakeTest {
  private val utc = TimeZone.UTC

  private fun withFixture(
    now: Instant = Instant.parse("2026-05-01T14:00:00Z"),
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
      Fixture(clock, scheduler, medications, schedules, intakes, unscheduled, doses, history).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun asNeededMedicationHasNoDosesNoRemindersAndRefusesSchedule() = withFixture {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    assertEquals(0, scheduler.rescheduleCount)
    assertTrue(doses.forDate(LocalDate(2026, 5, 1), utc).isEmpty())
    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))
    assertNull(doses.nextDoseFor(samplex.id, from = clock.current, timeZone = utc))
    assertTrue(doses.nextDosePerMedicationAfter(LocalDate(2026, 5, 1), clock.current, utc).isEmpty())

    assertFailsWith<IllegalArgumentException> {
      schedules.add(
        medicationId = samplex.id,
        times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 5, 1),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      schedules.addMedicationWithSchedule(
        medication = Medication(name = "Other", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
        times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 5, 1),
      )
    }
    assertEquals(0, scheduler.rescheduleCount)
  }

  @Test
  fun unscheduledIntakesForAsNeededAndScheduledMedicationAreStoredAndListedForTheirDay() = withFixture(
    now = Instant.parse("2026-05-01T15:00:00Z"),
  ) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val examplin = medications.add(
      Medication(name = "Examplin", strength = "50 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(20, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val reschedulesBefore = scheduler.rescheduleCount

    val extra = unscheduled.record(
      medicationId = examplin.id,
      amount = Amount.parse("0.5"),
      takenAt = Instant.parse("2026-05-01T14:00:00Z"),
    )
    val asNeeded = unscheduled.record(
      medicationId = samplex.id,
      amount = Amount.parse("2"),
      takenAt = Instant.parse("2026-05-01T11:15:00Z"),
    )

    assertNull(extra.dose)
    assertNull(asNeeded.dose)
    assertEquals(reschedulesBefore, scheduler.rescheduleCount)

    val dayLog = history.dayLog(LocalDate(2026, 5, 1), utc)
    assertEquals(1, dayLog.doses.size)
    assertNull(dayLog.doses.single().intake)
    assertEquals(listOf(asNeeded.id, extra.id), dayLog.unscheduledIntakes.map { it.intake.id })
    assertEquals(listOf("Samplex", "Examplin"), dayLog.unscheduledIntakes.map { it.medication.name })
    assertTrue(unscheduled.forDate(LocalDate(2026, 5, 2), utc).isEmpty())
  }

  @Test
  fun unscheduledIntakeRefusesArchivedMedicationFutureTimeAndBeforeMidnight() = withFixture(
    now = Instant.parse("2026-05-01T14:00:00Z"),
  ) {
    val active = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val archived = medications.add(
      Medication(name = "OldMed", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    medications.archive(archived.id)

    assertFailsWith<IllegalArgumentException> {
      unscheduled.record(archived.id, Amount.parse("1"), Instant.parse("2026-05-01T12:00:00Z"))
    }
    assertFailsWith<IllegalArgumentException> {
      unscheduled.record(active.id, Amount.parse("1"), Instant.parse("2026-05-01T14:01:00Z"))
    }
    assertFailsWith<IllegalArgumentException> {
      unscheduled.record(active.id, Amount.parse("1"), Instant.parse("2026-04-30T23:59:59Z"))
    }
  }

  @Test
  fun unscheduledIntakeCanBeUpdatedAndDeletedWithoutRescheduling() = withFixture(
    now = Instant.parse("2026-05-01T14:00:00Z"),
  ) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val saved = unscheduled.record(
      medicationId = samplex.id,
      amount = Amount.parse("1"),
      takenAt = Instant.parse("2026-05-01T11:00:00Z"),
    )

    val updated = unscheduled.update(
      id = saved.id,
      amount = Amount.parse("2"),
      takenAt = Instant.parse("2026-05-01T12:30:00Z"),
    )
    assertEquals(Amount.parse("2"), updated.amount)
    assertEquals(Instant.parse("2026-05-01T12:30:00Z"), updated.takenAt)

    unscheduled.delete(saved.id)
    assertTrue(unscheduled.forDate(LocalDate(2026, 5, 1), utc).isEmpty())
    assertEquals(0, scheduler.rescheduleCount)
  }

  @Test
  fun pastDayUnscheduledIntakeCannotBeUpdatedOrDeleted() = withFixture(
    now = Instant.parse("2026-03-07T12:00:00Z"),
  ) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val saved = unscheduled.record(
      medicationId = samplex.id,
      amount = Amount.parse("2"),
      takenAt = Instant.parse("2026-03-07T11:15:00Z"),
    )

    clock.current = Instant.parse("2026-03-10T12:00:00Z")
    assertFailsWith<IllegalArgumentException> {
      unscheduled.update(
        id = saved.id,
        amount = Amount.parse("1"),
        takenAt = Instant.parse("2026-03-10T11:00:00Z"),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      unscheduled.delete(saved.id)
    }

    val march7 = history.dayLog(LocalDate(2026, 3, 7), utc).unscheduledIntakes.single()
    assertEquals(saved.id, march7.intake.id)
    assertEquals(Amount.parse("2"), march7.intake.amount)
    assertEquals(Instant.parse("2026-03-07T11:15:00Z"), march7.intake.takenAt)
  }

  private class Fixture(
    val clock: FakeClock,
    val scheduler: FakeReminderScheduler,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val unscheduled: UnscheduledIntakeRepository,
    val doses: Doses,
    val history: History,
  )
}
