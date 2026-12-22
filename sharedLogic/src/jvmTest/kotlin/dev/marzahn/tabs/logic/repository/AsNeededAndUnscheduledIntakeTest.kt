package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.withLogicFixture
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

  @Test
  fun asNeededMedicationHasNoDosesNoRemindersAndRefusesSchedule() = withLogicFixture(
    now = Instant.parse("2026-05-01T14:00:00Z"),
  ) {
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
  fun unscheduledIntakesForAsNeededAndScheduledMedicationAreStoredAndListedForTheirDay() = withLogicFixture(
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
      examplin.id,
      UnscheduledIntakeEntry(Amount.parse("0.5"), Instant.parse("2026-05-01T14:00:00Z"), clock.current, utc),
    )
    val asNeeded = unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("2"), Instant.parse("2026-05-01T11:15:00Z"), clock.current, utc),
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
  fun unscheduledIntakeRefusesArchivedMedicationFutureTimeAndBeforeMidnight() = withLogicFixture(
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
      unscheduled.record(
        archived.id,
        UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-05-01T12:00:00Z"), clock.current, utc),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      unscheduled.record(
        active.id,
        UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-05-01T14:01:00Z"), clock.current, utc),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      unscheduled.record(
        active.id,
        UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-04-30T23:59:59Z"), clock.current, utc),
      )
    }
  }

  @Test
  fun unscheduledIntakeCanBeUpdatedAndDeletedWithoutRescheduling() = withLogicFixture(
    now = Instant.parse("2026-05-01T14:00:00Z"),
  ) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val saved = unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-05-01T11:00:00Z"), clock.current, utc),
    )

    val updated = unscheduled.update(
      saved.id,
      UnscheduledIntakeEntry(Amount.parse("2"), Instant.parse("2026-05-01T12:30:00Z"), clock.current, utc),
    )
    assertEquals(Amount.parse("2"), updated.amount)
    assertEquals(Instant.parse("2026-05-01T12:30:00Z"), updated.takenAt)

    unscheduled.delete(saved.id)
    assertTrue(unscheduled.forDate(LocalDate(2026, 5, 1), utc).isEmpty())
    assertEquals(0, scheduler.rescheduleCount)
  }

  @Test
  fun pastDayUnscheduledIntakeCannotBeUpdatedOrDeleted() = withLogicFixture(
    now = Instant.parse("2026-03-07T12:00:00Z"),
  ) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val saved = unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("2"), Instant.parse("2026-03-07T11:15:00Z"), clock.current, utc),
    )

    clock.current = Instant.parse("2026-03-10T12:00:00Z")
    assertFailsWith<IllegalArgumentException> {
      unscheduled.update(
        saved.id,
        UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-03-10T11:00:00Z"), clock.current, utc),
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
}
