package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ScheduleEditTest {
  private val utc = TimeZone.UTC

  private fun withFixture(
    now: Instant = Instant.parse("2026-03-01T06:00:00Z"),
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
      Fixture(clock, scheduler, medications, schedules, intakes, doses).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun editingScheduleMidDayKeepsPastAnsweredAndAlreadyDueDosesWithOldMissedAt() = withFixture(
    now = Instant.parse("2026-03-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val original = schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 1),
    )

    clock.current = Instant.parse("2026-03-09T08:05:00Z")
    val march9Morning = doses.forDate(LocalDate(2026, 3, 9), utc)[0]
    intakes.recordTakenForDose(
      dose = march9Morning.dose.ref,
      medicationId = med.id,
      amount = Amount.parse("1"),
      takenAt = clock.current,
    )

    clock.current = Instant.parse("2026-03-10T08:05:00Z")
    val reschedulesBefore = scheduler.rescheduleCount
    schedules.edit(
      scheduleId = original.id,
      times = listOf(
        ScheduleTime(LocalTime(6, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(9, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 1),
    )
    assertEquals(reschedulesBefore + 1, scheduler.rescheduleCount)

    val march10 = doses.forDate(LocalDate(2026, 3, 10), utc)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(9, 0)), march10.map { it.dose.scheduledAt.time })
    assertEquals(Amount.parse("1"), march10[0].dose.amount)
    assertEquals(Instant.parse("2026-03-10T20:00:00Z"), march10[0].dose.missedAt)
    assertEquals(Amount.parse("0.5"), march10[1].dose.amount)

    val march11 = doses.forDate(LocalDate(2026, 3, 11), utc)
    assertEquals(listOf(LocalTime(6, 0), LocalTime(9, 0)), march11.map { it.dose.scheduledAt.time })

    val march9After = doses.forDate(LocalDate(2026, 3, 9), utc)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(20, 0)), march9After.map { it.dose.scheduledAt.time })
    assertTrue(march9After[0].stateAt(clock.current) is DoseState.Taken)
    assertEquals(DoseState.Missed, march9After[1].stateAt(clock.current))
  }

  @Test
  fun takingFutureDoseEarlyBeforeEditKeepsRecordedIntakeWithoutDuplicateDose() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val original = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    clock.current = Instant.parse("2026-03-10T07:40:00Z")
    val earlyDose = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    intakes.recordTakenForDose(
      dose = earlyDose.dose.ref,
      medicationId = med.id,
      amount = Amount.parse("1"),
      takenAt = clock.current,
    )

    clock.current = Instant.parse("2026-03-10T07:50:00Z")
    schedules.edit(
      scheduleId = original.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(18, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    val today = doses.forDate(LocalDate(2026, 3, 10), utc)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(18, 0)), today.map { it.dose.scheduledAt.time })
    assertEquals(Amount.parse("1"), today[0].dose.amount)
    assertTrue(today[0].stateAt(clock.current) is DoseState.Taken)
    assertEquals(Amount.parse("0.5"), today[1].dose.amount)
    assertEquals(DoseState.Upcoming, today[1].stateAt(clock.current))
  }

  @Test
  fun changedEveryNDaysPatternCountsEditDayAsDayOneWhileUnchangedKeepsOriginalAnchor() = withFixture(
    now = Instant.parse("2026-03-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val original = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(3),
      startDate = LocalDate(2026, 3, 1),
    )

    clock.current = Instant.parse("2026-03-02T07:00:00Z")
    val samePattern = schedules.edit(
      scheduleId = original.id,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(3),
      startDate = LocalDate(2026, 3, 1),
    )
    assertTrue(doses.forDate(LocalDate(2026, 3, 2), utc).isEmpty())
    assertEquals(1, doses.forDate(LocalDate(2026, 3, 4), utc).size)

    clock.current = Instant.parse("2026-03-05T07:00:00Z")
    schedules.edit(
      scheduleId = samePattern.id,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(2),
      startDate = LocalDate(2026, 3, 1),
    )
    assertEquals(1, doses.forDate(LocalDate(2026, 3, 5), utc).size)
    assertTrue(doses.forDate(LocalDate(2026, 3, 6), utc).isEmpty())
    assertEquals(1, doses.forDate(LocalDate(2026, 3, 7), utc).size)
  }

  @Test
  fun editValidatesEndDateAndStartDateBounds() = withFixture(
    now = Instant.parse("2026-03-10T08:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val futureSchedule = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 15),
    )

    assertFailsWith<IllegalArgumentException> {
      schedules.edit(
        scheduleId = futureSchedule.id,
        times = futureSchedule.times,
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 9),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      schedules.edit(
        scheduleId = futureSchedule.id,
        times = futureSchedule.times,
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 15),
        endDate = LocalDate(2026, 3, 9),
      )
    }

    val moved = schedules.edit(
      scheduleId = futureSchedule.id,
      times = futureSchedule.times,
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
      endDate = LocalDate(2026, 3, 20),
    )
    assertNotNull(schedules.getActiveForMedication(med.id))
    assertEquals(LocalDate(2026, 3, 10), moved.startDate)

    assertFailsWith<IllegalArgumentException> {
      schedules.edit(
        scheduleId = moved.id,
        times = moved.times,
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 12),
      )
    }
  }

  private class Fixture(
    val clock: FakeClock,
    val scheduler: FakeReminderScheduler,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
  )
}
