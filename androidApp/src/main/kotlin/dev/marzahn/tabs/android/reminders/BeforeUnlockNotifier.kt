package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.content.Context
import dev.marzahn.tabs.android.notifications.AndroidNotificationShade
import dev.marzahn.tabs.android.notifications.NotificationShade
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.time.readSystem24HourFormat
import kotlinx.datetime.LocalDateTime

interface BeforeUnlockNotifier {
  fun show(dueAt: LocalDateTime, doseCount: Int, alert: Boolean)
  fun cancel(dueAt: LocalDateTime)
}

class AndroidBeforeUnlockNotifier internal constructor(
  private val context: Context,
  private val strings: ReminderStrings,
  shade: NotificationShade = AndroidNotificationShade(context),
) : BeforeUnlockNotifier {
  private val poster = ReminderPoster(context, shade)

  override fun show(dueAt: LocalDateTime, doseCount: Int, alert: Boolean) =
    poster.post(dueAt, notificationOf(dueAt, doseCount, alert), alert)

  override fun cancel(dueAt: LocalDateTime) = poster.cancel(dueAt)

  private fun notificationOf(dueAt: LocalDateTime, doseCount: Int, alert: Boolean): Notification {
    val dueTime = formatClockTime(dueAt.time, is24Hour = readSystem24HourFormat(context))
    return poster
      .namelessBuilder(dueAt, strings.medicationsDue(doseCount), strings.dueTime(dueTime), alert)
      .setContentIntent(ReminderIntents.openOnceUnlockedPendingIntent(context, dueAt))
      .setDeleteIntent(ReminderIntents.dismissedBeforeUnlockPendingIntent(context, dueAt))
      .build()
  }
}
