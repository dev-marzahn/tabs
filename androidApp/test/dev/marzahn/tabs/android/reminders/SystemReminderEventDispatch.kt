package dev.marzahn.tabs.android.reminders

import android.os.Build

internal suspend fun dispatchSystemReminderEvent(
  action: String,
  reminders: RemindersToAdjust<*>,
  sdkInt: Int = Build.VERSION_CODES.O,
): Boolean {
  val event = resolveSystemReminderEvent(action, sdkInt) ?: return false
  reminders.adjustTo(event)
  return true
}
