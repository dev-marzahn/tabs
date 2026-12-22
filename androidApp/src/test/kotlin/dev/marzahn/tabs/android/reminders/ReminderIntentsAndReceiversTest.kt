package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.content.Intent
import android.os.Build
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.FirstRun
import dev.marzahn.tabs.ui.navigation.Home
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderIntentsAndReceiversTest {
  @Test
  fun tapIntentRouteResolvesToDoseAnswerWithDueAtAndFallsBackOtherwise() {
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)

    assertEquals(DoseAnswer(dueAt), ReminderIntents.parseDoseAnswerRoute(dueAt.toString()))
    assertNull(ReminderIntents.parseDoseAnswerRoute(dueAtIso = null))
    assertNull(ReminderIntents.parseDoseAnswerRoute("not-a-timestamp"))

    assertEquals(
      DoseAnswer(dueAt),
      ReminderIntents.resolveInitialRoute(dueAt.toString(), firstRunCompleted = false),
    )
    assertEquals(
      Home,
      ReminderIntents.resolveInitialRoute(dueAtIso = null, firstRunCompleted = true),
    )
    assertEquals(
      FirstRun,
      ReminderIntents.resolveInitialRoute(dueAtIso = null, firstRunCompleted = false),
    )
    assertEquals(
      Home,
      ReminderIntents.resolveInitialRoute("invalid", firstRunCompleted = true),
    )
  }

  @Test
  fun systemReceiverReschedulesOnPackageReplaced() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.alarmGateway.scheduledAlarm = null

    assertTrue(
      dispatchSystemReminderEvent(
        Intent.ACTION_MY_PACKAGE_REPLACED,
        harness.coordinator,
        Build.VERSION_CODES.O,
      ),
    )
    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun systemReceiverReschedulesOnTimeChanged() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.alarmGateway.scheduledAlarm = null

    assertTrue(
      dispatchSystemReminderEvent(
        Intent.ACTION_TIME_CHANGED,
        harness.coordinator,
        Build.VERSION_CODES.O,
      ),
    )
    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun systemReceiverReschedulesOnTimeZoneChanged() = runBlocking {
    var zone: TimeZone = TimeZone.UTC
    val harness = ReminderCoordinatorTest.createHarness(
      initialNow = Instant.parse("2026-12-15T07:50:00Z"),
      zoneProvider = TimeZoneProvider { zone },
    )
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    zone = TimeZone.of("America/New_York")
    assertTrue(
      dispatchSystemReminderEvent(
        Intent.ACTION_TIMEZONE_CHANGED,
        harness.coordinator,
        Build.VERSION_CODES.O,
      ),
    )
    assertEquals(
      Instant.parse("2026-12-15T13:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun systemReceiverReschedulesOnExactAlarmPermissionChangeOnlyFromAndroid12() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.alarmGateway.scheduledAlarm = null

    assertFalse(
      dispatchSystemReminderEvent(
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        harness.coordinator,
        Build.VERSION_CODES.O,
      ),
    )
    assertNull(harness.alarmGateway.scheduledAlarm)

    assertTrue(
      dispatchSystemReminderEvent(
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        harness.coordinator,
        Build.VERSION_CODES.S,
      ),
    )
    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun systemReceiverIgnoresUnknownAction() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.alarmGateway.scheduledAlarm = null

    assertFalse(
      dispatchSystemReminderEvent(
        "android.intent.action.UNKNOWN",
        harness.coordinator,
        Build.VERSION_CODES.S,
      ),
    )
    assertNull(harness.alarmGateway.scheduledAlarm)
  }

  @Test
  fun systemReceiverFiresMissedReminderOnBootCompleted() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    harness.clock.current = Instant.parse("2026-12-15T09:00:00Z")
    assertTrue(
      dispatchSystemReminderEvent(
        Intent.ACTION_BOOT_COMPLETED,
        harness.coordinator,
        Build.VERSION_CODES.O,
      ),
    )
    assertEquals(1, harness.notifier.shown.size)
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun eachActionNameGivesItsAnswerAndAnUnknownNameOrAnUnreadableDueAtGivesNone() = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    val reminder = shownBeforeAnyRestore(LocalDateTime(2026, 12, 15, 8, 0))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    assertNull(ReminderIntents.parseDueAt(null))
    assertNull(ReminderIntents.parseDueAt("bad"))

    assertNull(resolveReminderAction("android.intent.action.UNKNOWN"))
    suspend fun tap(action: String) =
      harness.coordinator.onAction(reminder, assertNotNull(resolveReminderAction(action)))

    harness.clock.current = Instant.parse("2026-12-15T08:02:00Z")
    tap(ReminderIntents.ACTION_SNOOZE)
    assertIs<ReminderPhase.Snoozed>(harness.stateStore.reminders.single().phase)

    tap(ReminderIntents.ACTION_DISMISSED)
    assertTrue(harness.stateStore.reminders.isEmpty())

    tap(ReminderIntents.ACTION_TAKE_ALL)
    assertIs<Intake.Taken>(harness.intakeRepository.getAll().single())

    harness.intakeRepository.clearForDose(harness.intakeRepository.getAll().single().dose!!)
    tap(ReminderIntents.ACTION_SKIP_ALL)
    assertIs<Intake.Skipped>(harness.intakeRepository.getAll().single())
  }
}
