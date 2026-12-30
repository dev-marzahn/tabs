package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderMissedAndLifecycleTest {
  @Test
  fun multiTimeReminderGoesFromShadeWhenNextDoseIsDue() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T19:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    harness.fireEveryTenMinutes(from = "2026-12-15T20:00:00Z", until = "2026-12-16T07:50:00Z")

    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T08:00:00Z")

    assertEquals(listOf(LocalDateTime(2026, 12, 15, 20, 0)), harness.notifier.cancelled)
    assertEquals(LocalDateTime(2026, 12, 16, 8, 0), harness.notifier.shown.last().group.dueAt)
    assertEquals(
      listOf(LocalDateTime(2026, 12, 16, 8, 0)),
      harness.stateStore.reminders.map { it.dueAt },
    )
  }

  @Test
  fun reminderWithSomeDosesMissedUpdatesSilentlyForRemainingDoses() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(12, 5) to "1"),
    )
    harness.addScheduledMedication(
      name = "Sampline",
      times = listOf(LocalTime(8, 0) to "2"),
    )

    val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
    val fivePastNoon = LocalDateTime(2026, 12, 15, 12, 5)
    harness.fireEveryTenMinutes(from = "2026-12-15T08:00:00Z", until = "2026-12-15T12:00:00Z")
    assertEquals(2, harness.notifier.shown.last().group.doses.size)

    assertEquals(
      Instant.parse("2026-12-15T12:05:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    val shownBeforeFivePast = harness.notifier.shown.size
    harness.fireAlarmAt("2026-12-15T12:05:00Z")

    val newPosts = harness.notifier.shown.drop(shownBeforeFivePast)
    val updatedEightAm = newPosts.single { it.group.dueAt == eightAm }
    assertFalse(updatedEightAm.alert)
    assertEquals(listOf("Sampline"), updatedEightAm.group.doses.map { it.medication.name })
    assertTrue(eightAm !in harness.notifier.cancelled)

    val fivePastNoonPost = newPosts.single { it.group.dueAt == fivePastNoon }
    assertTrue(fivePastNoonPost.alert)
    assertEquals(listOf("Examplin"), fivePastNoonPost.group.doses.map { it.medication.name })

    harness.coordinator.onDismissed(fivePastNoon)
    harness.fireEveryTenMinutes(from = "2026-12-15T12:10:00Z", until = "2026-12-15T23:50:00Z")
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T00:00:00Z")
    assertEquals(listOf(fivePastNoon, eightAm), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
  }

  @Test
  fun bootCompletedSkipsAlreadyMissedDosesAndFiresOnlyStillDueToday() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(12, 0) to "1"),
    )

    harness.clock.current = Instant.parse("2026-12-15T13:00:00Z")
    harness.coordinator.catchUpAfterGap()

    assertEquals(1, harness.notifier.shown.size)
    assertEquals(LocalDateTime(2026, 12, 15, 12, 0), harness.notifier.shown.single().group.dueAt)
    assertEquals(
      listOf(LocalDateTime(2026, 12, 15, 12, 0)),
      harness.stateStore.reminders.map { it.dueAt },
    )
  }

  @Test
  fun snoozeWithLessThanFifteenMinutesBeforeMissedRemovesReminderAndSchedulesNoSnooze() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T19:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    val eightPm = LocalDateTime(2026, 12, 15, 20, 0)
    harness.fireAlarmAt("2026-12-15T20:00:00Z")

    harness.clock.current = Instant.parse("2026-12-16T07:50:00Z")
    harness.coordinator.onSnooze(eightPm)

    assertEquals(listOf(eightPm), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.clock.current = Instant.parse("2026-12-16T07:45:00Z")
    harness.coordinator.onSnooze(eightPm)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun snoozeJustBeforeCutoffFiresOnceAndStopsRepeatsBeforeMissed() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T19:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    val eightPm = LocalDateTime(2026, 12, 15, 20, 0)
    harness.fireAlarmAt("2026-12-15T20:00:00Z")

    harness.clock.current = Instant.parse("2026-12-16T07:44:00Z")
    harness.coordinator.onSnooze(eightPm)
    assertEquals(
      Instant.parse("2026-12-16T07:59:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T07:59:00Z")
    assertTrue(harness.notifier.shown.last().snoozed)
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T08:00:00Z")
    assertEquals(listOf(eightPm, eightPm), harness.notifier.cancelled)
    assertEquals(LocalDateTime(2026, 12, 16, 8, 0), harness.notifier.shown.last().group.dueAt)
  }

  @Test
  fun aSnoozedReminderGoesWhenItsDosesAreMissedBeforeItsTime() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    val snoozedUntil = { isoInstant: String ->
      ActiveReminder(LocalDateTime(2026, 12, 15, 8, 0), ReminderPhase.Snoozed(Instant.parse(isoInstant)))
    }
    harness.clock.current = Instant.parse("2026-12-15T23:50:00Z")

    val beforeMissed = snoozedUntil("2026-12-15T23:59:00Z")
    harness.stateStore.reminders = listOf(beforeMissed)
    harness.coordinator.catchUpAfterGap()
    assertEquals(listOf(beforeMissed), harness.stateStore.reminders)

    harness.stateStore.reminders = listOf(snoozedUntil("2026-12-16T00:00:00Z"))
    harness.coordinator.rescheduleUnlessAlarmPassed()
    assertTrue(harness.stateStore.reminders.isEmpty())
  }

  @Test
  fun snoozeAcrossPartialMissedCutoffFiresOnlyForRemainingDoses() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(12, 0) to "1"),
    )
    harness.addScheduledMedication(
      name = "Sampline",
      times = listOf(LocalTime(8, 0) to "2"),
    )

    val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    harness.clock.current = Instant.parse("2026-12-15T11:50:00Z")
    harness.coordinator.onSnooze(eightAm)

    assertEquals(
      Instant.parse("2026-12-15T12:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
    harness.fireAlarmAt("2026-12-15T12:00:00Z")
    harness.coordinator.onDismissed(LocalDateTime(2026, 12, 15, 12, 0))
    assertEquals(
      Instant.parse("2026-12-15T12:05:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T12:05:00Z")
    val snoozedPost = harness.notifier.shown.last()
    assertEquals(eightAm, snoozedPost.group.dueAt)
    assertTrue(snoozedPost.snoozed)
    assertEquals(listOf("Sampline"), snoozedPost.group.doses.map { it.medication.name })
  }

  @Test
  fun onceADayLateEveningRepeatsStopBeforeMidnightAndMovedClockNeverFiresRepeatAfterMissed() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T23:20:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(23, 30), "1")

    val dueAt = LocalDateTime(2026, 12, 15, 23, 30)
    harness.fireAlarmAt("2026-12-15T23:30:00Z")
    assertEquals(
      Instant.parse("2026-12-15T23:40:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T23:40:00Z")
    assertEquals(
      Instant.parse("2026-12-15T23:50:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T23:50:00Z")
    assertEquals(3, harness.notifier.shown.size)
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T00:00:00Z")
    assertEquals(3, harness.notifier.shown.size)
    assertEquals(listOf(dueAt), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T23:30:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T23:30:00Z")
    val countBeforeClockJump = harness.notifier.shown.size
    harness.clock.current = Instant.parse("2026-12-17T00:05:00Z")
    harness.coordinator.onAlarmFired(Instant.parse("2026-12-16T23:40:00Z"))

    assertEquals(countBeforeClockJump, harness.notifier.shown.size)
    assertTrue(LocalDateTime(2026, 12, 16, 23, 30) in harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
  }

  @Test
  fun editingScheduleMovesAlarmToNewTimeAndDropsRemovedTime() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    val medId = harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1"),
    )
    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    val schedule = requireNotNull(harness.scheduleRepository.getActiveForMedication(medId))
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(time = LocalTime(9, 30), amount = Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
      endDate = null,
    )

    assertEquals(
      Instant.parse("2026-12-15T09:30:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.clock.current = Instant.parse("2026-12-15T08:00:00Z")
    harness.coordinator.onAlarmFired(Instant.parse("2026-12-15T08:00:00Z"))
    assertTrue(harness.notifier.shown.isEmpty())

    harness.fireAlarmAt("2026-12-15T09:30:00Z")
    assertEquals(1, harness.notifier.shown.size)
    assertEquals(LocalDateTime(2026, 12, 15, 9, 30), harness.notifier.shown.single().group.dueAt)
  }

  @Test
  fun editingScheduleWhileDoseIsDueKeepsActiveReminderAndMovesFutureAlarm() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    val medId = harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.notifier.shown.size)

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    val schedule = requireNotNull(harness.scheduleRepository.getActiveForMedication(medId))
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(time = LocalTime(18, 0), amount = Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
      endDate = null,
    )

    assertTrue(harness.notifier.cancelled.isEmpty())
    assertEquals(1, harness.stateStore.reminders.size)
    assertEquals(
      Instant.parse("2026-12-15T08:10:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.coordinator.onDismissed(LocalDateTime(2026, 12, 15, 8, 0))
    assertEquals(
      Instant.parse("2026-12-15T18:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun archivingMedicationCancelsShowingReminderAndAlarmAndRestoringSchedulesAgain() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    val medId = harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.stateStore.reminders.size)

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    harness.medicationRepository.archive(medId)

    assertEquals(listOf(eightAm), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertNull(harness.alarmGateway.scheduledAlarm)

    harness.clock.current = Instant.parse("2026-12-15T10:00:00Z")
    harness.medicationRepository.restore(medId)

    assertEquals(
      Instant.parse("2026-12-15T20:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun archivingImmediatelyAfterScheduleEditInSameMinuteClearsAlarmWithoutCorruptingSchedule() =
    runBlocking {
      val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:10Z"))
      val medId = harness.addScheduledMedication(
        name = "Examplin",
        times = listOf(LocalTime(8, 0) to "1"),
      )
      val schedule = requireNotNull(harness.scheduleRepository.getActiveForMedication(medId))
      harness.scheduleRepository.edit(
        scheduleId = schedule.id,
        times = listOf(ScheduleTime(time = LocalTime(9, 30), amount = Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = schedule.startDate,
        endDate = null,
      )

      harness.clock.current = Instant.parse("2026-12-15T07:50:20Z")
      harness.medicationRepository.archive(medId)

      assertNull(harness.alarmGateway.scheduledAlarm)

      harness.medicationRepository.restore(medId)
      assertEquals(
        Instant.parse("2026-12-15T09:30:00Z").toEpochMilliseconds(),
        harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
      )
    }

  @Test
  fun archivingAfterScheduleEditWhileDoseIsDueCancelsShowingReminderAndStopsRepeats() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    val medId = harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.stateStore.reminders.size)

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    val schedule = requireNotNull(harness.scheduleRepository.getActiveForMedication(medId))
    harness.scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(time = LocalTime(18, 0), amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = schedule.startDate,
      endDate = null,
    )

    harness.clock.current = Instant.parse("2026-12-15T08:07:00Z")
    harness.medicationRepository.archive(medId)

    assertEquals(listOf(eightAm), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertNull(harness.alarmGateway.scheduledAlarm)

    val shownBeforeRepeat = harness.notifier.shown.size
    harness.clock.current = Instant.parse("2026-12-15T08:10:00Z")
    harness.coordinator.onAlarmFired(Instant.parse("2026-12-15T08:10:00Z"))
    assertEquals(shownBeforeRepeat, harness.notifier.shown.size)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertNull(harness.alarmGateway.scheduledAlarm)
  }

  @Test
  fun dismissingAtExactFireInstantSchedulesNextFutureDoseInsteadOfRefiringCurrent() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addScheduledMedication(
      name = "Examplin",
      times = listOf(LocalTime(8, 0) to "1", LocalTime(20, 0) to "1"),
    )

    val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    harness.coordinator.onDismissed(eightAm)

    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-15T20:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun asNeededMedicationNeverSetsAlarmEvenAfterReschedule() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.medicationRepository.add(
      Medication(
        name = "Samplex",
        strength = "500 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )

    assertNull(harness.alarmGateway.scheduledAlarm)

    harness.coordinator.reschedule()
    assertNull(harness.alarmGateway.scheduledAlarm)

    harness.coordinator.catchUpAfterGap()
    assertNull(harness.alarmGateway.scheduledAlarm)
    assertTrue(harness.notifier.shown.isEmpty())
  }

  private suspend fun ReminderCoordinatorTest.TestHarness.addScheduledMedication(
    name: String,
    times: List<Pair<LocalTime, String>>,
    startDate: LocalDate = LocalDate(2026, 12, 15),
  ): Long {
    val medication = medicationRepository.add(
      Medication(
        name = name,
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
    )
    scheduleRepository.add(
      medicationId = medication.id,
      times = times.map { (time, amount) ->
        ScheduleTime(time = time, amount = Amount.parse(amount))
      },
      dayPattern = DayPattern.Daily,
      startDate = startDate,
      endDate = null,
    )
    return medication.id
  }
}
