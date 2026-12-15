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
}

class AndroidReminderNotifier(
  private val context: Context,
  private val formatter: ReminderTextFormatter,
  private val is24HourFormat: () -> Boolean = { readSystem24HourFormat(context) },
) : ReminderNotifier {
  private val notificationManager: NotificationManager =
    requireNotNull(context.getSystemService(NotificationManager::class.java)) {
      "NotificationManager service unavailable"
    }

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
    notificationManager.createNotificationChannel(channel)
  }

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    if (!canPostNotifications()) return
    ensureChannel()
    if (!alert && isShowing(group, snoozed)) return
    val notification = buildNotification(group, snoozed, alert)
    notificationManager.notify(ReminderIntents.notificationId(group.dueAt), notification)
  }

  internal fun isShowing(group: ReminderGroup, snoozed: Boolean): Boolean {
    if (!canPostNotifications()) return false
    val notificationId = ReminderIntents.notificationId(group.dueAt)
    val active = notificationManager.activeNotifications.firstOrNull { it.id == notificationId }
    return active != null &&
      extractNotificationContent(active.notification) == formatter.format(
        group = group,
        snoozed = snoozed,
        is24Hour = is24HourFormat(),
      )
  }

  internal fun buildNotification(
    group: ReminderGroup,
    snoozed: Boolean,
    alert: Boolean,
  ): Notification {
    val content = formatter.format(
      group = group,
      snoozed = snoozed,
      is24Hour = is24HourFormat(),
    )
    return baseBuilder(group.dueAt, content, alert)
      .setContentTitle(content.publicTitle)
      .setContentText(content.publicText)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .build()
  }

  override fun cancel(dueAt: LocalDateTime) {
    notificationManager.cancel(ReminderIntents.notificationId(dueAt))
  }

  private fun canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED

  private fun baseBuilder(
    dueAt: LocalDateTime,
    content: ReminderNotificationContent,
    alert: Boolean,
  ): Notification.Builder {
    val openIntent = ReminderIntents.openDoseAnswerPendingIntent(context, dueAt)
    val dismissIntent = ReminderIntents.actionPendingIntent(
      context,
      ReminderIntents.ACTION_DISMISSED,
      dueAt,
    )
    val takeIntent = ReminderIntents.actionPendingIntent(
      context,
      ReminderIntents.ACTION_TAKE_ALL,
      dueAt,
    )
    val snoozeIntent = ReminderIntents.actionPendingIntent(
      context,
      ReminderIntents.ACTION_SNOOZE,
      dueAt,
    )
    val skipIntent = ReminderIntents.actionPendingIntent(
      context,
      ReminderIntents.ACTION_SKIP_ALL,
      dueAt,
    )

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
