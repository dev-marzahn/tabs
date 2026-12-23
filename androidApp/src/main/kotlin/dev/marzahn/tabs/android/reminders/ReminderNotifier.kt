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
  fun isShowing(dueAt: LocalDateTime): Boolean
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
  private val areNamesShown: () -> Boolean,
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

  override fun isShowing(dueAt: LocalDateTime): Boolean = shade.active(ReminderIntents.notificationId(dueAt)) != null

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    if (!shade.canPost()) return
    val id = ReminderIntents.notificationId(group.dueAt)
    val content = contentOf(group, snoozed)
    val nameless = namelessBuilder(group.dueAt, content, alert).build()
    val notification = content.namedDoses
      ?.let { namelessBuilder(group.dueAt, content, alert).naming(it).setPublicVersion(nameless).build() }
      ?: nameless
    if (!alert && shade.active(id)?.wording() == notification.wording()) return
    ensureChannel()
    shade.post(id, notification)
  }

  override fun cancel(dueAt: LocalDateTime) {
    shade.cancel(ReminderIntents.notificationId(dueAt))
  }

  override fun cancelAll() = shade.cancelAll()

  private fun contentOf(group: ReminderGroup, snoozed: Boolean): ReminderNotificationContent =
    formatter.format(
      group = group,
      snoozed = snoozed,
      is24Hour = is24HourFormat(),
      areNamesShown = areNamesShown(),
      fontScale = context.resources.configuration.fontScale,
    )

  private fun namelessBuilder(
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
      .setContentTitle(content.publicTitle)
      .setContentText(content.publicText)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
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

private fun Notification.Builder.naming(doses: NamedDoses): Notification.Builder =
  setContentText(doses.collapsed)
    .setStyle(Notification.BigTextStyle().bigText(doses.expanded))
    .setVisibility(Notification.VISIBILITY_PRIVATE)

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
