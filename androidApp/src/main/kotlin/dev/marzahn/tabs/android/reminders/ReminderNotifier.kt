package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.content.Context
import dev.marzahn.tabs.android.notifications.AndroidNotificationShade
import dev.marzahn.tabs.android.notifications.NotificationShade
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

class AndroidReminderNotifier internal constructor(
  private val context: Context,
  private val formatter: ReminderTextFormatter,
  private val restoreId: () -> Int,
  private val areNamesShown: () -> Boolean,
  private val is24HourFormat: () -> Boolean = { readSystem24HourFormat(context) },
  shade: NotificationShade = AndroidNotificationShade(context),
) : ReminderNotifier {
  private val poster = ReminderPoster(context, shade)

  override fun ensureChannel() = poster.ensureChannel()

  override fun isShowing(dueAt: LocalDateTime): Boolean = poster.isShowing(dueAt)

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    val content = contentOf(group, snoozed)
    val nameless = namelessBuilder(group.dueAt, content, alert).build()
    val notification = content.namedDoses
      ?.let { namelessBuilder(group.dueAt, content, alert).naming(it).setPublicVersion(nameless).build() }
      ?: nameless
    poster.post(group.dueAt, notification, alert)
  }

  override fun cancel(dueAt: LocalDateTime) = poster.cancel(dueAt)

  override fun cancelAll() = poster.cancelAll()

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
    val dismissIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_DISMISSED, reminder)
    val takeIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_TAKE_ALL, reminder)
    val snoozeIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_SNOOZE, reminder)
    val skipIntent = ReminderIntents.actionPendingIntent(context, ReminderIntents.ACTION_SKIP_ALL, reminder)
    return poster.namelessBuilder(dueAt, content.publicTitle, content.publicText, alert)
      .setContentIntent(ReminderIntents.openDoseAnswerPendingIntent(context, dueAt))
      .setDeleteIntent(dismissIntent)
      .addAction(Notification.Action.Builder(null, content.takeActionLabel, takeIntent).build())
      .addAction(Notification.Action.Builder(null, content.snoozeActionLabel, snoozeIntent).build())
      .addAction(Notification.Action.Builder(null, content.skipActionLabel, skipIntent).build())
  }
}

private fun Notification.Builder.naming(doses: NamedDoses): Notification.Builder =
  setContentText(doses.collapsed)
    .setStyle(Notification.BigTextStyle().bigText(doses.expanded))
    .setVisibility(Notification.VISIBILITY_PRIVATE)
