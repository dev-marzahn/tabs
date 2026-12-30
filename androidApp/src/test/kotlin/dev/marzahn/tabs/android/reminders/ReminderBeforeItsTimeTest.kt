package dev.marzahn.tabs.android.reminders

import android.content.Intent
import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderBeforeItsTimeTest {
  private val dueAt = LocalDateTime(2026, 12, 17, 8, 0)
  private var zone: TimeZone = TimeZone.UTC
  private val harness = ReminderCoordinatorTest.createHarness(
    initialNow = Instant.parse("2026-12-15T07:50:00Z"),
    zoneProvider = TimeZoneProvider { zone },
  )

  @Test
  fun repeatingReminderFiresAgainAtItsTimeAfterTheClockGoesBack() = runBlocking {
    leaveRepeating()
    assertGoesAndFiresAgainAfterTheClockGoesBack()
  }

  @Test
  fun snoozedReminderFiresAgainAtItsTimeAfterTheClockGoesBack() = runBlocking {
    leaveSnoozed()
    assertGoesAndFiresAgainAfterTheClockGoesBack()
  }

  @Test
  fun repeatingReminderFiresAgainAtItsTimeInATimeZoneFurtherWest() = runBlocking {
    leaveRepeating()
    assertGoesAndFiresAgainAfterMovingWest()
  }

  @Test
  fun snoozedReminderFiresAgainAtItsTimeInATimeZoneFurtherWest() = runBlocking {
    leaveSnoozed()
    assertGoesAndFiresAgainAfterMovingWest()
  }

  @Test
  fun takingALeftoverReminderBeforeItsTimeRecordsNothing() = runBlocking {
    leaveRepeating()
    harness.clock.current = Instant.parse("2026-12-16T12:00:00Z")

    harness.coordinator.onTakeAll(dueAt)

    harness.assertGone()
    harness.assertAlarmAt("2026-12-17T08:00:00Z")
  }

  @Test
  fun snoozingALeftoverReminderBeforeItsTimeKeepsItsTime() = runBlocking {
    leaveRepeating()
    harness.clock.current = Instant.parse("2026-12-17T07:50:00Z")

    harness.coordinator.onSnooze(dueAt)

    harness.assertGone()
    harness.assertAlarmAt("2026-12-17T08:00:00Z")
  }

  @Test
  fun reminderKeepsShowingWhenTheClockGoesBackToItsTime() = runBlocking {
    leaveRepeating()
    harness.fireAlarmAt("2026-12-17T08:10:00Z")
    val shown = harness.notifier.shown.toList()

    harness.clock.current = Instant.parse("2026-12-17T08:00:00Z")
    harness.coordinator.reschedule()

    assertTrue(harness.notifier.isShowing(dueAt))
    assertEquals(shown, harness.notifier.shown)
    assertTrue(harness.intakeRepository.getAll().isEmpty())
    harness.assertAlarmAt("2026-12-17T08:10:00Z")
  }

  @Test
  fun reminderShowingForHoursStillRepeatsEveryTenMinutesAfterTheClockGoesBack() = runBlocking {
    leaveRepeating()
    harness.fireEveryTenMinutes(from = "2026-12-17T08:10:00Z", until = "2026-12-17T12:00:00Z")

    setTheClockBackTo("2026-12-17T09:05:00Z")

    harness.fireEveryTenMinutes(from = "2026-12-17T09:15:00Z", until = "2026-12-17T12:35:00Z")
  }

  @Test
  fun snoozedReminderComesBackWithinFifteenMinutesAfterTheClockGoesBack() = runBlocking {
    leaveRepeating()
    harness.fireEveryTenMinutes(from = "2026-12-17T08:10:00Z", until = "2026-12-17T12:00:00Z")
    harness.coordinator.onSnooze(dueAt)

    setTheClockBackTo("2026-12-17T09:05:00Z")

    assertFalse(harness.notifier.isShowing(dueAt))
    harness.fireEveryTenMinutes(from = "2026-12-17T09:20:00Z", until = "2026-12-17T09:40:00Z")
  }

  @Test
  fun reminderAtATimeRepeatedByTheEndOfDaylightSavingStaysAndOnlyRepeats() = runBlocking {
    val london = TimeZone.of("Europe/London")
    val autumn = ReminderCoordinatorTest.createHarness(
      initialNow = Instant.parse("2026-10-24T12:00:00Z"),
      zoneProvider = TimeZoneProvider { london },
    )
    autumn.addDailyMedication(
      name = "Samplex",
      strength = "10 mg",
      time = LocalTime(1, 30),
      amount = "1",
      startDate = LocalDate(2026, 10, 25),
    )
    val firstHalfPastOne = "2026-10-25T00:30:00Z"
    val secondHalfPastOne = "2026-10-25T01:30:00Z"
    autumn.fireEveryTenMinutes(from = firstHalfPastOne, until = "2026-10-25T01:00:00Z")
    val shown = autumn.notifier.shown.toList()

    autumn.clock.current = Instant.parse("2026-10-25T01:05:00Z")
    autumn.coordinator.reschedule()

    assertTrue(autumn.notifier.isShowing(LocalDateTime(2026, 10, 25, 1, 30)))
    assertEquals(shown, autumn.notifier.shown)

    autumn.fireEveryTenMinutes(from = "2026-10-25T01:10:00Z", until = secondHalfPastOne)

    assertEquals(setOf(LocalDateTime(2026, 10, 25, 1, 30)), autumn.notifier.showing())
    autumn.assertAlarmAt("2026-10-25T01:40:00Z")
    assertTrue(autumn.intakeRepository.getAll().isEmpty())
  }

  private suspend fun leaveRepeating() {
    harness.addDailyMedication("Samplex", "10 mg", LocalTime(8, 0), "1")
    harness.fireAlarmAt("2026-12-17T08:00:00Z")
    assertIs<ReminderPhase.Repeating>(harness.stateStore.reminders.single().phase)
  }

  private suspend fun setTheClockBackTo(isoInstant: String) {
    harness.clock.current = Instant.parse(isoInstant)
    dispatchSystemReminderEvent(Intent.ACTION_TIME_CHANGED, harness.coordinator)
  }

  private suspend fun leaveSnoozed() {
    leaveRepeating()
    harness.coordinator.onSnooze(dueAt)
    assertIs<ReminderPhase.Snoozed>(harness.stateStore.reminders.single().phase)
  }

  private suspend fun assertGoesAndFiresAgainAfterTheClockGoesBack() {
    harness.clock.current = Instant.parse("2026-12-16T12:00:00Z")
    harness.assertGoesAndFiresAgainAt("2026-12-17T08:00:00Z")
  }

  private suspend fun assertGoesAndFiresAgainAfterMovingWest() {
    zone = TimeZone.of("America/New_York")
    harness.assertGoesAndFiresAgainAt("2026-12-17T13:00:00Z")
  }

  private suspend fun TestHarness.assertGoesAndFiresAgainAt(isoInstant: String) {
    coordinator.reschedule()

    assertGone()
    assertAlarmAt(isoInstant)

    fireAlarmAt(isoInstant)

    val fired = notifier.shown.last()
    assertEquals(dueAt, fired.group.dueAt)
    assertTrue(fired.alert)
    assertFalse(fired.snoozed)
    assertTrue(notifier.isShowing(dueAt))
  }

  private suspend fun TestHarness.assertGone() {
    assertFalse(notifier.isShowing(dueAt))
    assertTrue(stateStore.reminders.isEmpty())
    assertTrue(intakeRepository.getAll().isEmpty())
  }

  private fun TestHarness.assertAlarmAt(isoInstant: String) {
    assertEquals(
      Instant.parse(isoInstant).toEpochMilliseconds(),
      alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }
}
