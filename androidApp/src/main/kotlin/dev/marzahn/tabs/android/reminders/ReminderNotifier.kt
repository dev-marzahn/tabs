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
import kotlinx.datetime.LocalDateTime

interface ReminderNotifier {
  fun ensureChannel()
  fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean)
  fun cancel(dueAt: LocalDateTime)
}

class AndroidReminderNotifier(
  private val context: Context,
  private val formatter: ReminderTextFormatter,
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
    ensureChannel()
    if (!canPostNotifications()) return
    val privateNotification = buildNotification(group, snoozed, alert)
    notificationManager.notify(ReminderIntents.notificationId(group.dueAt), privateNotification)
  }

  internal fun buildNotification(
    group: ReminderGroup,
    snoozed: Boolean,
    alert: Boolean,
  ): Notification {
    val content = formatter.format(group, snoozed)
    val publicNotification = buildPublicNotification(group.dueAt, content, alert)
    return buildPrivateNotification(
      dueAt = group.dueAt,
      content = content,
      publicNotification = publicNotification,
      alert = alert,
    )
  }

  override fun cancel(dueAt: LocalDateTime) {
    notificationManager.cancel(ReminderIntents.notificationId(dueAt))
  }

  private fun canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED

  private fun buildPublicNotification(
    dueAt: LocalDateTime,
    content: ReminderNotificationContent,
    alert: Boolean,
  ): Notification =
    baseBuilder(dueAt, content, alert)
      .setContentTitle(content.publicTitle)
      .setContentText(content.publicText)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .build()

  private fun buildPrivateNotification(
    dueAt: LocalDateTime,
    content: ReminderNotificationContent,
    publicNotification: Notification,
    alert: Boolean,
  ): Notification {
    val builder = baseBuilder(dueAt, content, alert)
      .setContentTitle(content.title)
      .setContentText(content.collapsedText)
      .setVisibility(Notification.VISIBILITY_PRIVATE)
      .setPublicVersion(publicNotification)

    if (content.subText != null) {
      builder.setSubText(content.subText)
    }

    if (content.expandedLines.isNotEmpty()) {
      val style = Notification.InboxStyle()
      content.expandedLines.forEach(style::addLine)
      builder.setStyle(style)
    }

    return builder.build()
  }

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
