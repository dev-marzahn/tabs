package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderScheduleEditTest {
  private val eightAm = LocalDateTime(2026, 12, 15, 8, 0)

  @Test
  fun earlyTakeLeavesOnlyTheOtherMedicationInTheReminderAtEight() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:30:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", eightAm.time, "1")
    val first = harness.scheduleRepository.getAll().single()
    harness.addDailyMedication("Samplex", "5 mg", eightAm.time, "2")
    val other = harness.scheduleRepository.getAll().single { it.id != first.id }
    harness.clock.current = Instant.parse("2026-12-15T07:40:00Z")
    harness.intakeRepository.recordTakenForDose(
      dose = DoseRef(first.id, eightAm),
      medicationId = first.medicationId,
      amount = Amount.parse("1"),
      takenAt = harness.clock.current,
      recordedAt = harness.clock.current,
    )
    assertTrue(harness.notifier.shown.isEmpty())
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    val reminded = harness.notifier.shown.single().group.doses.single()
    assertEquals(other.medicationId, reminded.medication.id)
    assertEquals(DoseRef(other.id, eightAm), reminded.ref)
  }

  @Test
  fun earlyAnsweredDoseKeptAtSameTimeByEditDoesNotRemindAtThatTime() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:30:00Z"))
    harness.addDailyMedication(name = "Examplin", strength = "10 mg", time = LocalTime(8, 0), amount = "1")
    val schedule = harness.scheduleRepository.getAll().single()
    harness.clock.current = Instant.parse("2026-12-15T07:40:00Z")
    harness.intakeRepository.recordTakenForDose(
      dose = DoseRef(scheduleId = schedule.id, scheduledAt = eightAm),
      medicationId = schedule.medicationId,
      amount = Amount.parse("1"),
      takenAt = harness.clock.current,
      recordedAt = harness.clock.current,
    )

    harness.clock.current = Instant.parse("2026-12-15T07:50:00Z")
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(18, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
    )

    assertEquals(
      Instant.parse("2026-12-15T18:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
    assertTrue(harness.notifier.shown.isEmpty())
  }

  @Test
  fun dueDoseAnsweredFromReminderAfterEditIsRecordedWithItsOriginalAmount() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication(name = "Examplin", strength = "10 mg", time = LocalTime(8, 0), amount = "1")
    val schedule = harness.scheduleRepository.getAll().single()
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
    )

    harness.coordinator.onTakeAll(eightAm)

    val taken = assertIs<Intake.Taken>(harness.intakeRepository.getAll().single())
    assertEquals(DoseRef(scheduleId = schedule.id, scheduledAt = eightAm), taken.dose)
    assertEquals(Amount.parse("1"), taken.amount)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-15T09:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun alarmIsSetForTheNextDoseOfTheEarlierTimesWhenTheClockGoesBackBeforeAnEdit() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:00:00Z"))
    harness.addDailyMedication(name = "Examplin", strength = "10 mg", time = LocalTime(20, 0), amount = "1")
    val schedule = harness.scheduleRepository.getAll().single()
    harness.clock.current = Instant.parse("2026-12-20T12:00:00Z")
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
    )

    harness.clock.current = Instant.parse("2026-12-18T12:00:00Z")
    harness.coordinator.reschedule()

    assertEquals(
      Instant.parse("2026-12-18T20:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }
}
