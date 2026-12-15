package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.marzahn.tabs.android.di.ApplicationScope
import org.koin.core.context.GlobalContext

internal enum class SystemReminderEvent {
  BootCompleted,
  Reschedule,
}

internal fun resolveSystemReminderEvent(
  action: String?,
  sdkInt: Int = Build.VERSION.SDK_INT,
): SystemReminderEvent? = when (action) {
  Intent.ACTION_BOOT_COMPLETED -> SystemReminderEvent.BootCompleted
  Intent.ACTION_MY_PACKAGE_REPLACED,
  Intent.ACTION_TIME_CHANGED,
  Intent.ACTION_TIMEZONE_CHANGED,
  -> SystemReminderEvent.Reschedule
  AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
    if (sdkInt >= Build.VERSION_CODES.S) SystemReminderEvent.Reschedule else null
  else -> null
}

internal suspend fun dispatchSystemReminderEvent(
  action: String?,
  coordinator: ReminderCoordinator,
  sdkInt: Int = Build.VERSION.SDK_INT,
): Boolean {
  val event = resolveSystemReminderEvent(action, sdkInt) ?: return false
  when (event) {
    SystemReminderEvent.BootCompleted -> coordinator.onBootCompleted()
    SystemReminderEvent.Reschedule -> coordinator.reschedule()
  }
  return true
}

class ReminderSystemReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action
    if (resolveSystemReminderEvent(action) == null) return
    val koin = GlobalContext.get()
    val coordinator = koin.get<ReminderCoordinator>()
    val scope = koin.get<ApplicationScope>()
    goAsyncWork(scope) {
      dispatchSystemReminderEvent(action, coordinator)
    }
  }
}
