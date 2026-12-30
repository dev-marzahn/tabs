package dev.marzahn.tabs.android.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dev.marzahn.tabs.android.R
import kotlinx.datetime.LocalDateTime

internal interface ReminderShade {
  fun canPost(): Boolean
  fun ensureChannel(channel: NotificationChannel)
  fun active(id: Int): Notification?
  fun post(id: Int, notification: Notification)
  fun cancel(id: Int)
  fun cancelAll()
}

internal class AndroidReminderShade(private val context: Context) : ReminderShade {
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

internal class ReminderPoster(private val context: Context, private val shade: ReminderShade) {
  fun ensureChannel() {
    val channel = NotificationChannel(
      CHANNEL_ID,
      context.getString(R.string.reminder_channel_name),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.reminder_channel_description)
      enableVibration(true)
      lockscreenVisibility = Notification.VISIBILITY_PRIVATE
    }
    shade.ensureChannel(channel)
  }

  fun isShowing(dueAt: LocalDateTime): Boolean = shade.active(ReminderIntents.notificationId(dueAt)) != null

  fun cancel(dueAt: LocalDateTime) = shade.cancel(ReminderIntents.notificationId(dueAt))

  fun cancelAll() = shade.cancelAll()

  fun namelessBuilder(dueAt: LocalDateTime, title: String, text: String, alert: Boolean): Notification.Builder {
    val builder = Notification.Builder(context, CHANNEL_ID)
    if (!alert) {
      builder
        .setGroup("silent-${ReminderIntents.notificationId(dueAt)}")
        .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
    }
    return builder
      .setSmallIcon(R.drawable.ic_notification_tabs)
      .setColor(REMINDER_ACCENT_COLOR)
      .setCategory(Notification.CATEGORY_REMINDER)
      .setAutoCancel(false)
      .setContentTitle(title)
      .setContentText(text)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOnlyAlertOnce(!alert)
  }

  fun post(dueAt: LocalDateTime, notification: Notification, alert: Boolean) {
    if (!shade.canPost()) return
    val id = ReminderIntents.notificationId(dueAt)
    if (!alert && shade.active(id)?.wording() == notification.wording()) return
    ensureChannel()
    shade.post(id, notification)
  }

  private companion object {
    const val CHANNEL_ID = "reminders"
    const val REMINDER_ACCENT_COLOR = 0xFF4E57A9.toInt()
  }
}

private data class Wording(
  val texts: List<String?>,
  val actions: List<String>,
  val publicVersion: Wording?,
)

private fun Notification.wording(): Wording = Wording(
  texts = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
    .map { extras.getCharSequence(it)?.toString() },
  actions = actions.orEmpty().map { it.title.toString() },
  publicVersion = publicVersion?.wording(),
)
