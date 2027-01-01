package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.reminders.ReminderSnooze
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderSnoozeTest {
  private val eightAm = LocalDateTime(2026, 12, 15, 8, 0)

  @Test
  fun aReminderSnoozedInTheAppGoesAndComesBackMarkedSnoozedWithAllItsDoses() = withTwoDosesShowingAtEight {
    val backAt = snoozeInTheAppAt("2026-12-15T08:03:20Z")

    assertEquals(Instant.parse("2026-12-15T08:33:00Z"), backAt)
    assertFalse(notifier.isShowing(eightAm))
    assertComesBackAt("2026-12-15T08:33:00Z")
  }

  @Test
  fun aReminderSwipedAwayComesBackOnceSnoozedInTheApp() = withTwoDosesShowingAtEight {
    coordinator.onDismissed(eightAm)

    assertEquals(Instant.parse("2026-12-15T08:35:00Z"), snoozeInTheAppAt("2026-12-15T08:05:00Z"))
    assertComesBackAt("2026-12-15T08:35:00Z")
  }

  @Test
  fun aReminderThatNeverCameAfterADeviceRestoreComesOnceSnoozedInTheApp() = withTwoDosesShowingAtEight {
    coordinator.resetAfter(PassedDoses.NeverRemindedOf) {}
    assertFalse(notifier.isShowing(eightAm))

    assertEquals(Instant.parse("2026-12-15T08:35:00Z"), snoozeInTheAppAt("2026-12-15T08:05:00Z"))
    assertComesBackAt("2026-12-15T08:35:00Z")
  }

  @Test
  fun snoozingASnoozedReminderInTheAppCountsFromTheNewTap() = withTwoDosesShowingAtEight {
    coordinator.onSnooze(eightAm)

    assertEquals(Instant.parse("2026-12-15T08:50:00Z"), snoozeInTheAppAt("2026-12-15T08:20:00Z"))
    assertComesBackAt("2026-12-15T08:50:00Z")
  }

  @Test
  fun aSnoozeThatWouldEndOnceTheDosesAreMissedPutsTheReminderAwayForGood() = withTwoDosesShowingAtEight {
    assertNull(snoozeInTheAppAt("2026-12-15T23:30:00Z"))

    assertFalse(notifier.isShowing(eightAm))
    assertEquals(Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(), nextAlarmMillis())
  }

  private fun withTwoDosesShowingAtEight(block: suspend TestHarness.() -> Unit) = runBlocking {
    ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z")).run {
      addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
      addDailyMedication("Sampline", "5 mg", LocalTime(8, 0), "2")
      fireAlarmAt("2026-12-15T08:00:00Z")
      block()
    }
  }

  private suspend fun TestHarness.snoozeInTheAppAt(isoInstant: String): Instant? {
    clock.current = Instant.parse(isoInstant)
    val reminderSnooze: ReminderSnooze = coordinator
    return reminderSnooze.snooze(eightAm)
  }

  private suspend fun TestHarness.assertComesBackAt(isoInstant: String) {
    assertEquals(Instant.parse(isoInstant).toEpochMilliseconds(), nextAlarmMillis())
    fireAlarmAt(isoInstant)
    val shown = notifier.shown.last()
    assertEquals(eightAm, shown.group.dueAt)
    assertEquals(2, shown.group.doses.size)
    assertTrue(shown.snoozed)
    assertTrue(shown.alert)
  }

  private fun TestHarness.nextAlarmMillis(): Long? = alarmGateway.scheduledAlarm?.triggerAtMillis
}
