package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderReconcilerTest {
  private val utc = TimeZone.UTC
  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)

  @Test
  fun restoreCancelsWhenNoDosesRemainAndRepostsVisibleSilently() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    val doses = Doses(
      harness.medicationRepository,
      harness.scheduleRepository,
      harness.intakeRepository,
      harness.clock,
      TimeZoneProvider { utc },
    )
    val reconciler = ReminderReconciler(lazy { doses }, harness.notifier)
    val visible = ActiveReminder(
      dueAt = dueAt,
      phase = ReminderPhase.Silent,
      shownDoseCount = 1,
    )
    val staleDueAt = LocalDateTime(2026, 12, 15, 9, 0)
    val stale = ActiveReminder(
      dueAt = staleDueAt,
      phase = ReminderPhase.Silent,
      shownDoseCount = 1,
    )

    val restored = reconciler.processDue(
      reminders = listOf(visible, stale),
      now = Instant.parse("2026-12-15T08:45:00Z"),
      zone = utc,
      repostShowing = Repost.Always,
    )

    assertEquals(listOf(visible), restored)
    assertEquals(listOf(staleDueAt), harness.notifier.cancelled)
    assertEquals(1, harness.notifier.shown.size)
    assertFalse(harness.notifier.shown.single().alert)
    assertEquals(dueAt, harness.notifier.shown.single().group.dueAt)
  }

  @Test
  fun processDueRepostsSilentlyOnCountChangeAndAlertsWhenTriggerDue() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    val doses = Doses(
      harness.medicationRepository,
      harness.scheduleRepository,
      harness.intakeRepository,
      harness.clock,
      TimeZoneProvider { utc },
    )
    val reconciler = ReminderReconciler(lazy { doses }, harness.notifier)
    val pending = ActiveReminder(
      dueAt = dueAt,
      phase = ReminderPhase.Repeating(
        repeatsSent = 0,
        nextRepeatAt = Instant.parse("2026-12-15T08:10:00Z"),
      ),
      shownDoseCount = 2,
    )

    val updatedBeforeTrigger = reconciler.processDue(
      reminders = listOf(pending),
      now = Instant.parse("2026-12-15T08:05:00Z"),
      zone = utc,
      repostShowing = Repost.IfDosesChanged,
    )
    assertEquals(1, updatedBeforeTrigger.single().shownDoseCount)
    assertFalse(harness.notifier.shown.single().alert)

    val updatedAtTrigger = reconciler.processDue(
      reminders = updatedBeforeTrigger,
      now = Instant.parse("2026-12-15T08:10:00Z"),
      zone = utc,
      repostShowing = Repost.IfDosesChanged,
    )
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      ReminderPhase.Repeating(
        repeatsSent = 1,
        nextRepeatAt = Instant.parse("2026-12-15T08:20:00Z"),
      ),
      updatedAtTrigger.single().phase,
    )
  }

  @Test
  fun fireNewlyDueAlertsUntrackedGroupsAndSkipsTrackedOnes() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.addDailyMedication("Samplexin", "5 mg", LocalTime(8, 15), "1")
    val doses = Doses(
      harness.medicationRepository,
      harness.scheduleRepository,
      harness.intakeRepository,
      harness.clock,
      TimeZoneProvider { utc },
    )
    val reconciler = ReminderReconciler(lazy { doses }, harness.notifier)
    val secondDueAt = LocalDateTime(2026, 12, 15, 8, 15)

    val fired = reconciler.fireNewlyDue(
      trackedDueAts = setOf(dueAt),
      scheduledFireAt = Instant.parse("2026-12-15T08:00:00Z"),
      now = Instant.parse("2026-12-15T08:15:30Z"),
      zone = utc,
    )

    assertEquals(1, fired.size)
    assertEquals(secondDueAt, fired.single().dueAt)
    assertEquals(
      ReminderPhase.Repeating(
        repeatsSent = 0,
        nextRepeatAt = Instant.parse("2026-12-15T08:25:00Z"),
      ),
      fired.single().phase,
    )
    assertEquals(1, harness.notifier.shown.size)
    assertTrue(harness.notifier.shown.single().alert)
    assertEquals(secondDueAt, harness.notifier.shown.single().group.dueAt)
  }
}
