package dev.marzahn.tabs.ui.firstrun

data class ReminderPermissionState(
  val notificationsRequired: Boolean,
  val notificationsGranted: Boolean,
  val exactAlarmsRequired: Boolean,
  val exactAlarmsGranted: Boolean,
)

interface ReminderPermissions {
  fun currentState(): ReminderPermissionState
  fun requestNotifications()
  fun setNotificationResultListener(listener: ((Boolean) -> Unit)?)
  fun openNotificationSettings()
  fun openExactAlarmSettings()
}
