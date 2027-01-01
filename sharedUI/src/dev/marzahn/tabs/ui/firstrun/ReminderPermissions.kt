package dev.marzahn.tabs.ui.firstrun

data class ReminderPermissionState(
  val notificationsRequired: Boolean,
  val notificationsGranted: Boolean,
  val exactAlarmsRequired: Boolean,
  val exactAlarmsGranted: Boolean,
)

interface ReminderPermissions {
  fun currentState(): ReminderPermissionState
  suspend fun requestNotifications(): Boolean
  fun openNotificationSettings()
  fun openExactAlarmSettings()
}
