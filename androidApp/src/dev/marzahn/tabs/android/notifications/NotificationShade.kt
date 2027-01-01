package dev.marzahn.tabs.android.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dev.marzahn.tabs.android.R

private const val ACCENT_COLOR = 0xFF4E57A9.toInt()

internal interface NotificationShade {
  fun canPost(): Boolean
  fun ensureChannel(channel: NotificationChannel)
  fun active(id: Int): Notification?
  fun post(id: Int, notification: Notification)
  fun cancel(id: Int)
  fun cancelAll()
}

internal class AndroidNotificationShade(private val context: Context) : NotificationShade {
  private val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))

  override fun ensureChannel(channel: NotificationChannel) = manager.createNotificationChannel(channel)

  override fun active(id: Int): Notification? =
    manager.activeNotifications.firstOrNull { it.id == id }?.notification

  override fun canPost(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

  override fun post(id: Int, notification: Notification) = manager.notify(id, notification)

  override fun cancel(id: Int) = manager.cancel(id)

  override fun cancelAll() = manager.cancelAll()
}

internal fun publicNotificationBuilder(
  context: Context,
  channelId: String,
  title: String,
  text: String,
): Notification.Builder =
  Notification.Builder(context, channelId)
    .setSmallIcon(R.drawable.ic_notification_tabs)
    .setColor(ACCENT_COLOR)
    .setAutoCancel(false)
    .setContentTitle(title)
    .setContentText(text)
    .setVisibility(Notification.VISIBILITY_PUBLIC)
