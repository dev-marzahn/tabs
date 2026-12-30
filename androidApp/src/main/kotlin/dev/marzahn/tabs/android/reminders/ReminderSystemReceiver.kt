package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

internal enum class SystemReminderEvent {
  GapEnded,
  ClockChanged,
  ExactAlarmsAllowed,
}

internal fun resolveSystemReminderEvent(
  action: String?,
  sdkInt: Int = Build.VERSION.SDK_INT,
): SystemReminderEvent? = when (action) {
  Intent.ACTION_LOCKED_BOOT_COMPLETED,
  Intent.ACTION_BOOT_COMPLETED,
  Intent.ACTION_MY_PACKAGE_REPLACED,
  -> SystemReminderEvent.GapEnded
  Intent.ACTION_TIME_CHANGED,
  Intent.ACTION_TIMEZONE_CHANGED,
  -> SystemReminderEvent.ClockChanged
  AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
    if (sdkInt >= Build.VERSION_CODES.S) SystemReminderEvent.ExactAlarmsAllowed else null
  else -> null
}

interface RemindersToAdjust<out Outcome> {
  suspend fun catchUpAfterGap(): Outcome

  suspend fun rescheduleUnlessAlarmPassed(): Outcome

  suspend fun reschedule(): Outcome
}

internal suspend fun <Outcome> RemindersToAdjust<Outcome>.adjustTo(event: SystemReminderEvent): Outcome = when (event) {
  SystemReminderEvent.GapEnded -> catchUpAfterGap()
  SystemReminderEvent.ClockChanged -> rescheduleUnlessAlarmPassed()
  SystemReminderEvent.ExactAlarmsAllowed -> reschedule()
}

class ReminderSystemReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    resolveSystemReminderEvent(intent.action)?.let { event ->
      runReminderWork(doneBeforeUnlock = { it.adjustTo(event) }) { it.adjustTo(event) }
    }
  }
}
