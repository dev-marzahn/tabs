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

internal suspend fun dispatchSystemReminderEvent(
  action: String?,
  coordinator: ReminderCoordinator,
  sdkInt: Int = Build.VERSION.SDK_INT,
): Boolean {
  val event = resolveSystemReminderEvent(action, sdkInt) ?: return false
  when (event) {
    SystemReminderEvent.GapEnded -> coordinator.catchUpAfterGap()
    SystemReminderEvent.ClockChanged -> coordinator.rescheduleUnlessAlarmPassed()
    SystemReminderEvent.ExactAlarmsAllowed -> coordinator.reschedule()
  }
  return true
}

class ReminderSystemReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action
    if (resolveSystemReminderEvent(action) == null) return
    runReminderWork { coordinator ->
      dispatchSystemReminderEvent(action, coordinator)
    }
  }
}
