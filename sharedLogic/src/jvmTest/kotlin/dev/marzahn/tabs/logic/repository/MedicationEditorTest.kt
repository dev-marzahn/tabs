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
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class MedicationEditorTest {

  private class FailingReminderScheduler(
    var failure: Exception? = null,
  ) : ReminderScheduler {
    override val exactAlarmsAllowed: Boolean = true
    var rescheduleCount: Int = 0

    override suspend fun reschedule() {
      rescheduleCount += 1
      failure?.let { throw it }
    }
  }

  private class Fixture(
    val clock: FakeClock,
    val scheduler: FailingReminderScheduler,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val editor: MedicationEditor,
    val doses: Doses,
  )

  private val utc = TimeZone.UTC

  private fun withFixture(
    now: Instant = Instant.parse("2026-03-01T07:00:00Z"),
    block: suspend Fixture.() -> Unit,
  ) = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(now)
      val scheduler = FailingReminderScheduler()
      val timeZoneProvider = TimeZoneProvider { utc }
      val tx = RoomTransactionRunner(db)
      val versioning = ScheduleVersioning(db.scheduleDao())
      val medications = MedicationRepository(db.medicationDao(), versioning, db.intakeDao(), tx, scheduler, clock)
      val schedules = ScheduleRepository(
        db.scheduleDao(),
        versioning,
        db.medicationDao(),
        tx,
        scheduler,
        clock,
        timeZoneProvider,
      )
      val intakes = IntakeRepository(db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
      val editor = MedicationEditor(
        db.medicationDao(),
        db.scheduleDao(),
        versioning,
        db.intakeDao(),
        tx,
        scheduler,
        clock,
        timeZoneProvider,
      )
      val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
      Fixture(clock, scheduler, medications, schedules, intakes, editor, doses).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun saveEditVersionsScheduleSoPastDosesKeepIntakesAndFutureFollowNewSchedule() = withFixture() {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 1),
    )

    clock.current = Instant.parse("2026-03-10T08:03:00Z")
    val morning = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    intakes.recordTakenForDose(
      dose = morning.dose.ref,
      medicationId = saved.medication.id,
      amount = Amount.parse("1"),
      takenAt = clock.current,
    )

    clock.current = Instant.parse("2026-03-10T12:00:00Z")
    val result = editor.saveEdit(
      medicationId = saved.medication.id,
      details = MedicationDetailsUpdate(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
      scheduleEdit = ScheduleEditData(
        times = listOf(
          ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
          ScheduleTime(LocalTime(18, 0), Amount.parse("0.5")),
        ),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 1),
        endDate = null,
      ),
    )

    val savedResult = assertIs<SaveMedicationEditResult.Saved>(result)
    assertTrue(savedResult.reminderScheduled)

    val todayDoses = doses.forDate(LocalDate(2026, 3, 10), utc)
    assertEquals(2, todayDoses.size)
    assertEquals(LocalTime(8, 0), todayDoses[0].dose.scheduledAt.time)
    assertEquals(Amount.parse("1"), todayDoses[0].dose.amount)
    assertIs<DoseState.Taken>(todayDoses[0].stateAt(clock.current))
    assertEquals(LocalTime(18, 0), todayDoses[1].dose.scheduledAt.time)
    assertEquals(Amount.parse("0.5"), todayDoses[1].dose.amount)
    assertEquals(DoseState.Upcoming, todayDoses[1].stateAt(clock.current))
  }

  @Test
  fun saveEditChangesUnitAndTimesTogetherAtomicallyWhenNoIntakesExist() = withFixture(
    now = Instant.parse("2026-03-10T09:00:00Z"),
  ) {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(name = "Demoxil", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    val result = editor.saveEdit(
      medicationId = saved.medication.id,
      details = MedicationDetailsUpdate(
        name = "Demoxil",
        strength = "5 mg/5 ml",
        form = MedicationForm.Liquid,
        unit = "ml",
      ),
      scheduleEdit = ScheduleEditData(
        times = listOf(
          ScheduleTime(LocalTime(10, 0), Amount.parse("2.5")),
          ScheduleTime(LocalTime(20, 0), Amount.parse("5")),
        ),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 10),
        endDate = null,
      ),
    )

    val savedResult = assertIs<SaveMedicationEditResult.Saved>(result)
    assertEquals("ml", savedResult.medication.unit)
    assertEquals(MedicationForm.Liquid, savedResult.medication.form)
    val activeSchedule = schedules.getActiveForMedication(saved.medication.id)
    assertEquals(
      listOf(
        ScheduleTime(LocalTime(10, 0), Amount.parse("2.5")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("5")),
      ),
      activeSchedule?.times,
    )
  }

  @Test
  fun aRejectedScheduleLeavesTheSavedDetailsAndScheduleUntouched() = withFixture(
    now = Instant.parse("2026-03-10T09:00:00Z"),
  ) {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(name = "Demoxil", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    assertFailsWith<IllegalArgumentException> {
      editor.saveEdit(
        medicationId = saved.medication.id,
        details = MedicationDetailsUpdate(name = "Renamed", form = MedicationForm.Liquid, unit = "ml"),
        scheduleEdit = ScheduleEditData(
          times = listOf(ScheduleTime(LocalTime(10, 0), Amount.parse("2.5"))),
          dayPattern = DayPattern.Daily,
          startDate = LocalDate(2026, 3, 10),
          endDate = LocalDate(2026, 3, 9),
        ),
      )
    }

    assertEquals(saved.medication, medications.getById(saved.medication.id))
    assertEquals(saved.schedule, schedules.getActiveForMedication(saved.medication.id))
  }

  @Test
  fun saveEditReturnsGoneWhenMedicationWasArchivedOrDeleted() = withFixture(
    now = Instant.parse("2026-03-10T09:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    medications.archive(med.id)

    val archivedResult = editor.saveEdit(
      medicationId = med.id,
      details = MedicationDetailsUpdate(name = "Samplex 2", form = MedicationForm.Tablet, unit = "tablet"),
      scheduleEdit = null,
    )
    assertEquals(SaveMedicationEditResult.Gone, archivedResult)

    val missingResult = editor.saveEdit(
      medicationId = 999L,
      details = MedicationDetailsUpdate(name = "Ghost", form = MedicationForm.Tablet, unit = "tablet"),
      scheduleEdit = null,
    )
    assertEquals(SaveMedicationEditResult.Gone, missingResult)
  }

  @Test
  fun saveEditReturnsReminderScheduledFalseWhenRescheduleThrows() = withFixture(
    now = Instant.parse("2026-03-10T09:00:00Z"),
  ) {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    scheduler.failure = IllegalStateException("Alarm failure")

    val result = editor.saveEdit(
      medicationId = saved.medication.id,
      details = MedicationDetailsUpdate(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      scheduleEdit = ScheduleEditData(
        times = listOf(ScheduleTime(LocalTime(18, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 3, 10),
        endDate = null,
      ),
    )

    val savedResult = assertIs<SaveMedicationEditResult.Saved>(result)
    assertFalse(savedResult.reminderScheduled)
    val activeSchedule = schedules.getActiveForMedication(saved.medication.id)
    assertEquals(listOf(ScheduleTime(LocalTime(18, 0), Amount.parse("1"))), activeSchedule?.times)
  }

  @Test
  fun saveEditRefusesUnitChangeOnceMedicationHasAnIntake() = withFixture(
    now = Instant.parse("2026-03-10T07:00:00Z"),
  ) {
    val saved = schedules.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    clock.current = Instant.parse("2026-03-10T08:05:00Z")
    val morning = doses.forDate(LocalDate(2026, 3, 10), utc).single()
    intakes.recordTakenForDose(
      dose = morning.dose.ref,
      medicationId = saved.medication.id,
      amount = Amount.parse("1"),
      takenAt = clock.current,
    )

    assertFailsWith<IllegalArgumentException> {
      editor.saveEdit(
        medicationId = saved.medication.id,
        details = MedicationDetailsUpdate(name = "Examplin", form = MedicationForm.Liquid, unit = "ml"),
        scheduleEdit = ScheduleEditData(
          times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("5"))),
          dayPattern = DayPattern.Daily,
          startDate = LocalDate(2026, 3, 10),
          endDate = null,
        ),
      )
    }
  }
}
