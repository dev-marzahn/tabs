package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleClosed
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class MedicationLifecycleTest {
  private val utc = TimeZone.UTC

  private fun withFixture(
    now: Instant = Instant.parse("2026-03-19T06:00:00Z"),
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
  fun archivingDropsUnansweredDosesKeepsIntakesAndPastMissedAndRestoringResumesFromNow() = withFixture(
    now = Instant.parse("2026-03-18T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 18),
    )

    clock.current = Instant.parse("2026-03-18T08:10:00Z")
    val march18Dose = doses.forDate(LocalDate(2026, 3, 18), utc).single()
    intakes.recordTakenForDose(march18Dose.dose.ref, med.id, Amount.parse("1"), clock.current)

    clock.current = Instant.parse("2026-03-20T09:00:00Z")
    val reschedulesBeforeArchive = scheduler.rescheduleCount
    val archived = medications.archive(med.id).medication
    assertEquals(clock.current, archived.archivedAt)
    assertEquals(reschedulesBeforeArchive + 1, scheduler.rescheduleCount)

    assertTrue(medications.observeActive().first().isEmpty())
    assertEquals(listOf(med.id), medications.observeArchived().first().map { it.id })
    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))
    assertNull(doses.nextDoseFor(med.id, from = clock.current, timeZone = utc))
    assertTrue(doses.nextDosePerMedicationAfter(LocalDate(2026, 3, 20), clock.current, utc).isEmpty())

    assertTrue(doses.forDate(LocalDate(2026, 3, 20), utc).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 21), utc).isEmpty())
    val march18History = doses.forDate(LocalDate(2026, 3, 18), utc).single()
    assertTrue(march18History.stateAt(clock.current) is DoseState.Taken)
    val march19History = doses.forDate(LocalDate(2026, 3, 19), utc).single()
    assertEquals(DoseState.Missed, march19History.stateAt(clock.current))

    clock.current = Instant.parse("2026-03-25T10:00:00Z")
    val reschedulesBeforeRestore = scheduler.rescheduleCount
    val restored = medications.restore(med.id)
    assertIs<RestoreMedicationResult.Scheduled>(restored)
    assertFalse(restored.medication.isArchived)
    assertEquals(med.id, restored.schedule.medicationId)
    assertTrue(restored.reminderScheduled)
    assertEquals(reschedulesBeforeRestore + 1, scheduler.rescheduleCount)

    assertTrue(doses.forDate(LocalDate(2026, 3, 22), utc).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 25), utc).isEmpty())
    val march26 = doses.forDate(LocalDate(2026, 3, 26), utc)
    assertEquals(1, march26.size)
    assertEquals(LocalTime(8, 0), march26.single().dose.scheduledAt.time)
    assertNotNull(doses.nextReminder(from = clock.current, timeZone = utc))
  }

  @Test
  fun restoringSchedulePastEndDateProducesNoDosesUntilEdited() = withFixture(
    now = Instant.parse("2026-03-10T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "ShortCourse", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
      endDate = LocalDate(2026, 3, 15),
    )

    clock.current = Instant.parse("2026-03-12T10:00:00Z")
    medications.archive(med.id)

    clock.current = Instant.parse("2026-03-20T10:00:00Z")
    medications.restore(med.id)

    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))
    assertTrue(doses.forDate(LocalDate(2026, 3, 20), utc).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 21), utc).isEmpty())
  }

  @Test
  fun archivingAfterScheduleEditWhileDoseIsDueDropsUnansweredDoseAndKeepsPastMissed() = withFixture(
    now = Instant.parse("2026-03-19T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val original = schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 19),
    )

    clock.current = Instant.parse("2026-03-20T08:05:00Z")
    schedules.edit(
      scheduleId = original.id,
      times = listOf(ScheduleTime(LocalTime(18, 0), Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 19),
    )

    clock.current = Instant.parse("2026-03-20T08:07:00Z")
    medications.archive(med.id)

    assertTrue(doses.forDate(LocalDate(2026, 3, 20), utc).isEmpty())
    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))

    val march19 = doses.forDate(LocalDate(2026, 3, 19), utc)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(20, 0)), march19.map { it.dose.scheduledAt.time })
    assertTrue(march19.all { it.stateAt(clock.current) == DoseState.Missed })

    clock.current = Instant.parse("2026-03-20T10:00:00Z")
    medications.restore(med.id)

    val march20AfterRestore = history.dayLog(LocalDate(2026, 3, 20), utc).doses
    assertEquals(listOf(LocalTime(18, 0)), march20AfterRestore.map { it.dose.scheduledAt.time })

    val march19BeforeIntake = history.dayLog(LocalDate(2026, 3, 19), utc).doses
    assertEquals(listOf(LocalTime(8, 0), LocalTime(20, 0)), march19BeforeIntake.map { it.dose.scheduledAt.time })
    assertTrue(march19BeforeIntake.all { it.stateAt(clock.current) == DoseState.Missed })

    val march19EightAm = march19BeforeIntake.first()
    intakes.recordTakenForDose(
      dose = march19EightAm.dose.ref,
      medicationId = med.id,
      amount = Amount.parse("1"),
      takenAt = clock.current,
    )

    val march19AfterIntake = history.dayLog(LocalDate(2026, 3, 19), utc).doses
    assertEquals(2, march19AfterIntake.size)
    assertTrue(march19AfterIntake[0].stateAt(clock.current) is DoseState.Taken)
    assertEquals(DoseState.Missed, march19AfterIntake[1].stateAt(clock.current))
    assertEquals(
      listOf(LocalTime(18, 0)),
      history.dayLog(LocalDate(2026, 3, 20), utc).doses.map { it.dose.scheduledAt.time },
    )
  }

  @Test
  fun archivingInSameMinuteAsScheduleEditClampsVersionAndProducesNoDosesFromThatMoment() = withFixture(
    now = Instant.parse("2026-03-20T07:50:10Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val original = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 20),
    )

    schedules.edit(
      scheduleId = original.id,
      times = listOf(ScheduleTime(LocalTime(9, 30), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 20),
    )

    clock.current = Instant.parse("2026-03-20T07:50:20Z")
    medications.archive(med.id)

    val stored = schedules.getForMedication(med.id)
    assertEquals(2, stored.size)
    assertEquals(ScheduleClosed.ByEdit(Instant.parse("2026-03-20T07:51:00Z")), stored[0].closed)
    assertEquals(Instant.parse("2026-03-20T07:51:00Z"), stored[1].effectiveFrom)
    assertEquals(ScheduleClosed.ByArchive(Instant.parse("2026-03-20T07:51:00Z")), stored[1].closed)
    assertTrue(doses.forDate(LocalDate(2026, 3, 20), utc).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 21), utc).isEmpty())
    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))
  }

  @Test
  fun changingUnitWithoutIntakesRequiresReenteringScheduleAmounts() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val scheduledMed = medications.add(
      Medication(name = "OldName", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = scheduledMed.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    assertFailsWith<IllegalArgumentException> {
      medications.updateDetails(
        scheduledMed.id,
        MedicationDetailsUpdate(
          name = "NewName",
          strength = "20 mg",
          form = MedicationForm.Liquid,
          unit = "ml",
          replacementAmountsByTime = null,
        ),
      )
    }

    val reschedulesBefore = scheduler.rescheduleCount
    val changedUnit = medications.updateDetails(
      scheduledMed.id,
      MedicationDetailsUpdate(
        name = "NewName",
        strength = "20 mg",
        form = MedicationForm.Liquid,
        unit = "ml",
        replacementAmountsByTime = mapOf(LocalTime(8, 0) to Amount.parse("5")),
      ),
    )
    assertEquals("ml", changedUnit.unit)
    assertEquals(reschedulesBefore + 1, scheduler.rescheduleCount)
    val doseAfter = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    assertEquals(Amount.parse("5"), doseAfter.dose.amount)
    assertEquals("NewName", doseAfter.dose.medication.name)

    val asNeeded = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val reschedulesBeforeAsNeeded = scheduler.rescheduleCount
    val updatedAsNeeded = medications.updateDetails(
      asNeeded.id,
      MedicationDetailsUpdate(name = "Samplex", strength = null, form = MedicationForm.Drops, unit = "drop"),
    )
    assertEquals("drop", updatedAsNeeded.unit)
    assertEquals(reschedulesBeforeAsNeeded, scheduler.rescheduleCount)
  }

  @Test
  fun changingUnitRefusesMismatchedScheduleTimes() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val scheduledMed = medications.add(
      Medication(name = "OldName", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = scheduledMed.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    assertFailsWith<IllegalArgumentException> {
      medications.updateDetails(
        scheduledMed.id,
        MedicationDetailsUpdate(
          name = "NewName",
          strength = "20 mg",
          form = MedicationForm.Liquid,
          unit = "ml",
          replacementAmountsByTime = mapOf(LocalTime(6, 0) to Amount.parse("5")),
        ),
      )
    }
  }

  @Test
  fun changingUnitVersionsScheduleSoPastDosesKeepOriginalTimeAndAmount() = withFixture(
    now = Instant.parse("2026-03-09T06:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 9),
    )

    clock.current = Instant.parse("2026-03-10T12:00:00Z")
    medications.updateDetails(
      med.id,
      MedicationDetailsUpdate(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Liquid,
        unit = "ml",
        replacementAmountsByTime = mapOf(LocalTime(8, 0) to Amount.parse("5")),
      ),
    )

    val march9 = doses.forDate(LocalDate(2026, 3, 9), utc).single()
    assertEquals(LocalTime(8, 0), march9.dose.scheduledAt.time)
    assertEquals(Amount.parse("1"), march9.dose.amount)
    assertEquals(DoseState.Missed, march9.stateAt(clock.current))

    val march10 = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    assertEquals(LocalTime(8, 0), march10.dose.scheduledAt.time)
    assertEquals(Amount.parse("1"), march10.dose.amount)
    assertEquals("tablet", march10.dose.medication.unit)

    val march11 = doses.forDate(LocalDate(2026, 3, 11), utc).single()
    assertEquals(LocalTime(8, 0), march11.dose.scheduledAt.time)
    assertEquals(Amount.parse("5"), march11.dose.amount)
    assertEquals("ml", march11.dose.medication.unit)
    assertEquals(march11.dose, doses.nextReminder(clock.current, utc)?.doses?.single())

    intakes.recordTakenForDose(march10.dose.ref, med.id, march10.dose.amount, clock.current)
    val recorded = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    assertTrue(recorded.stateAt(clock.current) is DoseState.Taken)
    assertEquals("tablet", recorded.dose.medication.unit)
  }

  @Test
  fun changingUnitOnArchivedMedicationKeepsPastDosesUnchangedAndRestoresWithNewAmounts() = withFixture(
    now = Instant.parse("2026-03-09T06:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 9),
    )

    clock.current = Instant.parse("2026-03-10T12:00:00Z")
    medications.archive(med.id)

    clock.current = Instant.parse("2026-03-11T10:00:00Z")
    val reschedulesBeforeUnitChange = scheduler.rescheduleCount
    medications.updateDetails(
      med.id,
      MedicationDetailsUpdate(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Liquid,
        unit = "ml",
        replacementAmountsByTime = mapOf(LocalTime(8, 0) to Amount.parse("5")),
      ),
    )
    assertEquals(reschedulesBeforeUnitChange, scheduler.rescheduleCount)

    val march9WhileArchived = doses.forDate(LocalDate(2026, 3, 9), utc).single()
    assertEquals(Amount.parse("1"), march9WhileArchived.dose.amount)
    assertEquals("tablet", march9WhileArchived.dose.medication.unit)
    assertEquals(DoseState.Missed, march9WhileArchived.stateAt(clock.current))
    assertTrue(doses.forDate(LocalDate(2026, 3, 10), utc).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 11), utc).isEmpty())
    assertNull(doses.nextReminder(from = clock.current, timeZone = utc))

    clock.current = Instant.parse("2026-03-12T07:00:00Z")
    val reschedulesBeforeRestore = scheduler.rescheduleCount
    medications.restore(med.id)
    assertEquals(reschedulesBeforeRestore + 1, scheduler.rescheduleCount)

    val march12Restored = doses.forDate(LocalDate(2026, 3, 12), utc).single()
    assertEquals(LocalTime(8, 0), march12Restored.dose.scheduledAt.time)
    assertEquals(Amount.parse("5"), march12Restored.dose.amount)
    assertEquals("ml", march12Restored.dose.medication.unit)

    val march9AfterRestore = doses.forDate(LocalDate(2026, 3, 9), utc).single()
    assertEquals(Amount.parse("1"), march9AfterRestore.dose.amount)
  }

  @Test
  fun fixingDetailsUpdatesCurrentViewAndLocksUnitOnceIntakeExists() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "OldName", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    clock.current = Instant.parse("2026-03-10T08:05:00Z")
    val dose = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    intakes.recordTakenForDose(dose.dose.ref, med.id, Amount.parse("1"), clock.current)
    assertTrue(medications.hasIntakes(med.id))

    assertFailsWith<IllegalArgumentException> {
      medications.updateDetails(
        med.id,
        MedicationDetailsUpdate(name = "OldName", strength = "10 mg", form = MedicationForm.Capsule, unit = "capsule"),
      )
    }

    medications.updateDetails(
      med.id,
      MedicationDetailsUpdate(name = "FixedName", strength = "25 mg", form = MedicationForm.Capsule, unit = "tablet"),
    )
    val doseAfterFix = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    assertEquals("FixedName", doseAfterFix.dose.medication.name)
    assertEquals("25 mg", doseAfterFix.dose.medication.strength)
    assertEquals(MedicationForm.Capsule, doseAfterFix.dose.medication.form)
    assertEquals("tablet", doseAfterFix.dose.medication.unit)
  }

  @Test
  fun medicationWithNoIntakeCanBeDeletedAndOneWithIntakeCannot() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val unused = medications.add(Medication(name = "Mistake", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = unused.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    val reschedulesBeforeDelete = scheduler.rescheduleCount
    medications.delete(unused.id)
    assertEquals(reschedulesBeforeDelete + 1, scheduler.rescheduleCount)
    assertNull(medications.getById(unused.id))
    assertTrue(schedules.getForMedication(unused.id).isEmpty())
    assertTrue(doses.forDate(LocalDate(2026, 3, 10), utc).isEmpty())

    val usedAsNeeded = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    unscheduled.record(usedAsNeeded.id, Amount.parse("1"), Instant.parse("2026-03-10T06:30:00Z"))
    assertFailsWith<IllegalStateException> {
      medications.delete(usedAsNeeded.id)
    }
    assertNotNull(medications.getById(usedAsNeeded.id))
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
