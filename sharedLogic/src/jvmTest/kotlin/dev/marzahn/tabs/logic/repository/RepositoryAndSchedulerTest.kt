package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class RepositoryAndSchedulerTest {
  private fun withDatabase(
    now: Instant = Instant.parse("2026-05-01T06:00:00Z"),
    block: suspend TestFixture.() -> Unit,
  ) = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(now)
      val scheduler = FakeReminderScheduler()
      val timeZoneProvider = TimeZoneProvider { TimeZone.UTC }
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
      val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
      TestFixture(
        clock = clock,
        scheduler = scheduler,
        medications = medications,
        schedules = schedules,
        intakes = intakes,
        doses = doses,
      ).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun recordingIntakeReplacesNothingElseAndMarksDoseNoLongerDue() = withDatabase {
    val medA = medications.add(
      Medication(name = "Med A", strength = "50 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    val medB = medications.add(Medication(name = "Med B", form = MedicationForm.Liquid, unit = "ml"))
    val schedA = schedules.add(
      medicationId = medA.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.50")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val schedB = schedules.add(
      medicationId = medB.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("2.50"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val eightAm = LocalDateTime(2026, 5, 1, 8, 0)
    val eightAmUtc = Instant.parse("2026-05-01T08:00:00Z")
    val refA = DoseRef(schedA.id, eightAm)
    val refB = DoseRef(schedB.id, eightAm)

    clock.current = Instant.parse("2026-05-01T08:03:00Z")
    val savedA = intakes.record(
      Intake.Taken(
        medicationId = medA.id,
        dose = refA,
        takenAt = Instant.parse("2026-05-01T08:02:00Z"),
        amount = Amount.parse("0.50"),
        recordedAt = clock.current,
      ),
    )

    val stillDueAtEight = doses.dueAt(eightAmUtc, TimeZone.UTC)
    assertEquals(1, stillDueAtEight.size)
    assertEquals(medB.id, stillDueAtEight.single().medication.id)
    assertEquals(1, doses.dueAt(Instant.parse("2026-05-01T20:00:00Z"), TimeZone.UTC).size)

    intakes.record(
      Intake.Skipped(
        id = savedA.id,
        medicationId = medB.id,
        dose = refB,
        skippedAt = Instant.parse("2026-05-01T08:03:00Z"),
      ),
    )

    assertTrue(doses.dueAt(eightAmUtc, TimeZone.UTC).isEmpty())
    assertEquals(2, intakes.getAll().size)
    val loadedA = assertNotNull(intakes.getForDose(refA)) as Intake.Taken
    assertEquals("0.50", loadedA.amount.toDecimalString())
    assertTrue(intakes.getForDose(refB) is Intake.Skipped)
  }

  @Test
  fun recordAllSavesBatchAtomicallyAndReschedulesOnce() = withDatabase {
    val medA = medications.add(Medication(name = "Med A", form = MedicationForm.Tablet, unit = "tablet"))
    val medB = medications.add(Medication(name = "Med B", form = MedicationForm.Liquid, unit = "ml"))
    val schedA = schedules.add(
      medicationId = medA.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val schedB = schedules.add(
      medicationId = medB.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("2.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val beforeBatch = scheduler.rescheduleCount
    val eightAm = LocalDateTime(2026, 5, 1, 8, 0)

    val saved = intakes.recordAll(
      listOf(
        Intake.Taken(
          medicationId = medA.id,
          dose = DoseRef(schedA.id, eightAm),
          takenAt = Instant.parse("2026-05-01T08:00:00Z"),
          amount = Amount.parse("1"),
          recordedAt = Instant.parse("2026-05-01T08:00:00Z"),
        ),
        Intake.Taken(
          medicationId = medB.id,
          dose = DoseRef(schedB.id, eightAm),
          takenAt = Instant.parse("2026-05-01T08:00:00Z"),
          amount = Amount.parse("2.5"),
          recordedAt = Instant.parse("2026-05-01T08:00:00Z"),
        ),
      ),
    )

    assertEquals(2, saved.size)
    assertEquals(beforeBatch + 1, scheduler.rescheduleCount)
    assertTrue(doses.dueAt(Instant.parse("2026-05-01T08:00:00Z"), TimeZone.UTC).isEmpty())
  }

  @Test
  fun recordAndRecordAllKeepTheMomentOfTheAnswer() = withDatabase {
    val medA = medications.add(Medication(name = "Med A", form = MedicationForm.Tablet, unit = "tablet"))
    val medB = medications.add(Medication(name = "Med B", form = MedicationForm.Tablet, unit = "tablet"))
    val schedA = schedules.add(
      medicationId = medA.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val schedB = schedules.add(
      medicationId = medB.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val eightAm = LocalDateTime(2026, 5, 1, 8, 0)
    val earlierTakenAt = Instant.parse("2026-05-01T08:05:00Z")
    val answeredAt = Instant.parse("2026-05-01T10:14:59Z")

    clock.current = Instant.parse("2026-05-01T10:15:00Z")
    val savedSingle = intakes.record(
      Intake.Taken(
        medicationId = medA.id,
        dose = DoseRef(schedA.id, eightAm),
        takenAt = earlierTakenAt,
        amount = Amount.parse("1"),
        recordedAt = answeredAt,
      ),
    ) as Intake.Taken
    assertEquals(answeredAt, savedSingle.recordedAt)
    assertEquals(answeredAt, (intakes.getForDose(DoseRef(schedA.id, eightAm)) as Intake.Taken).recordedAt)

    val savedBatch = intakes.recordAll(
      listOf(
        Intake.Taken(
          medicationId = medB.id,
          dose = DoseRef(schedB.id, eightAm),
          takenAt = earlierTakenAt,
          amount = Amount.parse("1"),
          recordedAt = answeredAt,
        ),
      ),
    )
    assertEquals(answeredAt, (savedBatch.single() as Intake.Taken).recordedAt)
    assertEquals(answeredAt, (intakes.getForDose(DoseRef(schedB.id, eightAm)) as Intake.Taken).recordedAt)
  }

  @Test
  fun reminderSchedulerIsCalledOnEveryChangeThatMovesNextReminder() = withDatabase {
    val med = medications.add(Medication(name = "TabsTest", form = MedicationForm.Tablet, unit = "tablet"))
    assertEquals(0, scheduler.rescheduleCount)

    val schedule = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    assertEquals(1, scheduler.rescheduleCount)
    assertEquals(clock.now(), schedule.effectiveFrom)

    val doseRef = DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 8, 0))
    clock.current = Instant.parse("2026-05-01T08:00:00Z")
    intakes.record(
      Intake.Taken(
        medicationId = med.id,
        dose = doseRef,
        takenAt = Instant.parse("2026-05-01T08:00:00Z"),
        amount = Amount.parse("1"),
        recordedAt = clock.current,
      ),
    )
    assertEquals(2, scheduler.rescheduleCount)

    intakes.clearForDose(doseRef)
    assertEquals(3, scheduler.rescheduleCount)

    medications.archive(med.id)
    assertEquals(4, scheduler.rescheduleCount)
  }

  @Test
  fun deletingMedicationWithRecordedIntakeIsRefusedAndKeepsScheduleAndIntakesIntact() = withDatabase {
    val med = medications.add(Medication(name = "History Med", form = MedicationForm.Capsule, unit = "capsule"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val morningRef = DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 8, 0))
    clock.current = Instant.parse("2026-05-01T08:00:00Z")
    intakes.record(
      Intake.Taken(
        medicationId = med.id,
        dose = morningRef,
        takenAt = Instant.parse("2026-05-01T08:00:00Z"),
        amount = Amount.parse("1"),
        recordedAt = clock.current,
      ),
    )

    assertFailsWith<IllegalStateException> {
      medications.delete(med.id)
    }

    val preserved = intakes.getForMedication(med.id).single()
    assertEquals(morningRef, preserved.dose)
    assertNotNull(schedules.getActiveForMedication(med.id))
  }

  @Test
  fun recordingIntakeWithoutDoseReferenceIsRejected() = withDatabase {
    val med = medications.add(Medication(name = "Med", form = MedicationForm.Tablet, unit = "tablet"))
    assertFailsWith<IllegalArgumentException> {
      intakes.record(
        Intake.Taken(
          medicationId = med.id,
          dose = null,
          takenAt = Instant.parse("2026-05-01T08:00:00Z"),
          amount = Amount.parse("1"),
          recordedAt = Instant.parse("2026-05-01T08:00:00Z"),
        ),
      )
    }
  }

  @Test
  fun recordAllRejectsDuplicateDoseRefsWithoutWritingOrRescheduling() = withDatabase {
    val med = medications.add(Medication(name = "Med", form = MedicationForm.Tablet, unit = "tablet"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val ref = DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 8, 0))
    val beforeCount = scheduler.rescheduleCount

    assertFailsWith<IllegalArgumentException> {
      intakes.recordAll(
        listOf(
          Intake.Taken(
            medicationId = med.id,
            dose = ref,
            takenAt = Instant.parse("2026-05-01T08:00:00Z"),
            amount = Amount.parse("1"),
            recordedAt = Instant.parse("2026-05-01T08:00:00Z"),
          ),
          Intake.Skipped(
            medicationId = med.id,
            dose = ref,
            skippedAt = Instant.parse("2026-05-01T08:01:00Z"),
          ),
        ),
      )
    }

    assertEquals(beforeCount, scheduler.rescheduleCount)
    assertTrue(intakes.getAll().isEmpty())
  }

  @Test
  fun getForScheduledRangeFiltersByExclusiveEndDateAndSupportsUnbounded() = withDatabase {
    val med = medications.add(Medication(name = "Med", form = MedicationForm.Tablet, unit = "tablet"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(0, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(23, 59), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val day1Start = DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 0, 0))
    val day1End = DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 23, 59))
    val day2Start = DoseRef(schedule.id, LocalDateTime(2026, 5, 2, 0, 0))
    intakes.recordAll(
      listOf(
        Intake.Taken(
          medicationId = med.id,
          dose = day1Start,
          takenAt = Instant.parse("2026-05-01T00:00:00Z"),
          amount = Amount.parse("1"),
          recordedAt = Instant.parse("2026-05-01T00:00:00Z"),
        ),
        Intake.Taken(
          medicationId = med.id,
          dose = day1End,
          takenAt = Instant.parse("2026-05-01T23:59:00Z"),
          amount = Amount.parse("1"),
          recordedAt = Instant.parse("2026-05-01T23:59:00Z"),
        ),
        Intake.Taken(
          medicationId = med.id,
          dose = day2Start,
          takenAt = Instant.parse("2026-05-02T00:00:00Z"),
          amount = Amount.parse("1"),
          recordedAt = Instant.parse("2026-05-02T00:00:00Z"),
        ),
      ),
    )

    val day1Only = intakes.getForScheduledRange(
      fromInclusive = LocalDate(2026, 5, 1),
      toExclusive = LocalDate(2026, 5, 2),
    )
    assertEquals(setOf(day1Start, day1End), day1Only.map { it.dose }.toSet())

    val fromDay1Unbounded = intakes.getForScheduledRange(fromInclusive = LocalDate(2026, 5, 1))
    assertEquals(setOf(day1Start, day1End, day2Start), fromDay1Unbounded.map { it.dose }.toSet())
  }

  @Test
  fun addMedicationWithScheduleSavesAtomicallyAndReschedulesOnce() = withDatabase {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    assertTrue(saved.reminderScheduled)
    assertEquals(1, scheduler.rescheduleCount)
    assertEquals(listOf(saved.medication), medications.getAll())
    assertEquals(listOf(saved.schedule), schedules.getForMedication(saved.medication.id))
  }

  private class TestFixture(
    val clock: FakeClock,
    val scheduler: FakeReminderScheduler,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
  )
}

class MedicationWithScheduleFailureTest {
  @Test
  fun insertMedicationWithScheduleRollsBackMedicationWhenTimesInsertFails() = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
      val schedule = Schedule(
        medicationId = 0,
        times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 5, 1),
        effectiveFrom = Instant.parse("2026-05-01T06:00:00Z"),
      )
      val duplicateTimes = listOf(
        ScheduleTimeEntity(scheduleId = 0, hour = 8, minute = 0, amount = "1"),
        ScheduleTimeEntity(scheduleId = 0, hour = 8, minute = 0, amount = "2"),
      )

      val tx = RoomTransactionRunner(db)
      assertFailsWith<Exception> {
        tx.runInTransaction {
          val medId = db.medicationDao().insert(medication.toEntity())
          db.scheduleDao().insertWithTimes(
            schedule.toEntity().copy(medicationId = medId),
            duplicateTimes,
          )
        }
      }

      assertTrue(db.medicationDao().getAll().isEmpty())
      assertTrue(db.scheduleDao().getAll().isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun addMedicationWithScheduleKeepsCommitAndFlagsReminderFailureWhenRescheduleThrows() = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(Instant.parse("2026-05-01T06:00:00Z"))
      val failingScheduler = object : ReminderScheduler {
        override val exactAlarmsAllowed: Boolean = true
        override suspend fun reschedule() {
          error("AlarmManager unavailable")
        }
      }
      val tx = RoomTransactionRunner(db)
      val timeZoneProvider = TimeZoneProvider { TimeZone.UTC }
      val versioning = ScheduleVersioning(db.scheduleDao())
      val schedules = ScheduleRepository(
        db.scheduleDao(),
        versioning,
        db.medicationDao(),
        tx,
        failingScheduler,
        clock,
        timeZoneProvider,
      )
      val medications = MedicationRepository(
        db.medicationDao(),
        db.stockDao(),
        versioning,
        db.intakeDao(),
        tx,
        failingScheduler,
        clock,
      )

      val saved = schedules.addMedicationWithSchedule(
        medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
        times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 5, 1),
      )

      assertFalse(saved.reminderScheduled)
      assertEquals(listOf(saved.medication), medications.getAll())
      assertEquals(listOf(saved.schedule), schedules.getForMedication(saved.medication.id))
    } finally {
      db.close()
    }
  }
}
