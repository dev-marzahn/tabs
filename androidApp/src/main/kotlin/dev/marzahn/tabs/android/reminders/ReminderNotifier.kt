package dev.marzahn.tabs.android.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.ui.time.readSystem24HourFormat
import kotlinx.datetime.LocalDateTime

interface ReminderNotifier {
  fun ensureChannel()
  fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean)
  fun cancel(dueAt: LocalDateTime)
  fun cancelAll()
}

internal interface ReminderShade {
  fun canPost(): Boolean
  fun ensureChannel(channel: NotificationChannel)
  fun active(id: Int): Notification?
  fun post(id: Int, notification: Notification)
  fun cancel(id: Int)
  fun cancelAll()
}

private class AndroidReminderShade(private val context: Context) : ReminderShade {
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

class AndroidReminderNotifier internal constructor(
  private val context: Context,
  private val formatter: ReminderTextFormatter,
  private val restoreId: () -> Int,
  private val is24HourFormat: () -> Boolean = { readSystem24HourFormat(context) },
  private val shade: ReminderShade = AndroidReminderShade(context),
) : ReminderNotifier {
  override fun ensureChannel() {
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

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    if (!shade.canPost()) return
    val id = ReminderIntents.notificationId(group.dueAt)
    val content = formatter.format(group, snoozed, is24Hour = is24HourFormat())
    if (!alert && shade.active(id)?.let(::extractNotificationContent) == content) return
    ensureChannel()
    val builder = baseBuilder(group.dueAt, content, alert)
      .setContentTitle(content.publicTitle)
      .setContentText(content.publicText)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
    if (!alert) {
      builder.setGroup("silent-$id").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
    }
    shade.post(id, builder.build())
  }

  override fun cancel(dueAt: LocalDateTime) {
    shade.cancel(ReminderIntents.notificationId(dueAt))
  }

  override fun cancelAll() = shade.cancelAll()

  private fun baseBuilder(
    dueAt: LocalDateTime,
    content: ReminderNotificationContent,
    alert: Boolean,
  ): Notification.Builder {
    val reminder = ShownReminder(dueAt, restoreId())
    val openIntent = ReminderIntents.openDoseAnswerPendingIntent(context, dueAt)
    val dismissIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_DISMISSED, reminder)
    val takeIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_TAKE_ALL, reminder)
    val snoozeIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_SNOOZE, reminder)
    val skipIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_SKIP_ALL, reminder)

    return Notification.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_tabs)
      .setColor(REMINDER_ACCENT_COLOR)
      .setCategory(Notification.CATEGORY_REMINDER)
      .setAutoCancel(false)
      .setOnlyAlertOnce(!alert)
      .setContentIntent(openIntent)
      .setDeleteIntent(dismissIntent)
      .addAction(Notification.Action.Builder(null, content.takeActionLabel, takeIntent).build())
      .addAction(Notification.Action.Builder(null, content.snoozeActionLabel, snoozeIntent).build())
      .addAction(Notification.Action.Builder(null, content.skipActionLabel, skipIntent).build())
  }

  companion object {
    const val CHANNEL_ID = "reminders"
    const val REMINDER_ACCENT_COLOR = 0xFF4E57A9.toInt()
  }
}

private const val EXPECTED_ACTION_COUNT = 3

private fun extractNotificationContent(notification: Notification): ReminderNotificationContent? {
  val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
  val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
  val actions = notification.actions.orEmpty().mapNotNull { it.title?.toString() }
  return if (title != null && text != null && actions.size == EXPECTED_ACTION_COUNT) {
    ReminderNotificationContent(
      publicTitle = title,
      publicText = text,
      takeActionLabel = actions[0],
      snoozeActionLabel = actions[1],
      skipActionLabel = actions[2],
    )
  } else {
    null
  }
}
