package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action?.let(::resolveReminderAction) ?: return
    val dueAt = ReminderIntents.parseDueAt(intent.getStringExtra(ReminderIntents.EXTRA_DUE_AT_ISO)) ?: return
    val restoreId = intent.getIntExtra(ReminderIntents.EXTRA_RESTORE_ID, RestoreMark().restoreId)
    runReminderWork { it.onAction(ShownReminder(dueAt, restoreId), action) }
  }
}

internal fun resolveReminderAction(action: String): ReminderAction? = when (action) {
  ReminderIntents.ACTION_TAKE_ALL -> ReminderAction.TakeAll
  ReminderIntents.ACTION_SKIP_ALL -> ReminderAction.SkipAll
  ReminderIntents.ACTION_SNOOZE -> ReminderAction.Snooze
  ReminderIntents.ACTION_DISMISSED -> ReminderAction.Dismiss
  else -> null
}
