package dev.marzahn.tabs.android.permissions

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions

class AndroidReminderPermissions(
  private val context: Context,
  private val notificationRelay: NotificationPermissionRelay,
) : ReminderPermissions {

  override fun currentState(): ReminderPermissionState {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    val notificationsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val notificationsGranted = notificationManager.areNotificationsEnabled() && (
      !notificationsRequired ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
      )

    val exactAlarmsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val exactAlarmsGranted = if (exactAlarmsRequired) {
      context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    } else {
      true
    }

    return ReminderPermissionState(
      notificationsRequired = notificationsRequired,
      notificationsGranted = notificationsGranted,
      exactAlarmsRequired = exactAlarmsRequired,
      exactAlarmsGranted = exactAlarmsGranted,
    )
  }

  override fun requestNotifications() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && notificationRelay.request()) {
      return
    }
    notificationRelay.deliverResult(currentState().notificationsGranted)
  }

  override fun setNotificationResultListener(listener: ((Boolean) -> Unit)?) {
    notificationRelay.setResultListener(listener)
  }

  override fun openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  override fun openExactAlarmSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
      data = Uri.fromParts("package", context.packageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }
}
