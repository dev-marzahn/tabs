package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.app.NotificationChannel
import dev.marzahn.tabs.android.notifications.NotificationShade
import kotlinx.datetime.LocalDateTime

internal class TestShade : NotificationShade {
  private val posted = mutableMapOf<Int, Notification>()

  override fun canPost(): Boolean = true

  override fun ensureChannel(channel: NotificationChannel) = Unit

  override fun active(id: Int): Notification? = posted[id]

  override fun post(id: Int, notification: Notification) {
    posted[id] = notification
  }

  override fun cancel(id: Int) {
    posted.remove(id)
  }

  override fun cancelAll() = posted.clear()

  fun showing(dueAt: LocalDateTime): Notification = posted.getValue(ReminderIntents.notificationId(dueAt))
}
