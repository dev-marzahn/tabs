package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.android.notifications.NotificationShade
import dev.marzahn.tabs.android.notifications.publicNotificationBuilder
import kotlinx.datetime.LocalDateTime

internal class ReminderPoster(private val context: Context, private val shade: NotificationShade) {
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
    val builder = publicNotificationBuilder(context, CHANNEL_ID, title, text)
    if (!alert) {
      builder
        .setGroup("silent-${ReminderIntents.notificationId(dueAt)}")
        .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
    }
    return builder
      .setCategory(Notification.CATEGORY_REMINDER)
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
