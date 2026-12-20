package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val dueAtIso = intent.getStringExtra(ReminderIntents.EXTRA_DUE_AT_ISO)
    if (ReminderIntents.parseDueAt(dueAtIso) == null) return
    runReminderWork { coordinator ->
      dispatchReminderAction(action, dueAtIso, coordinator)
    }
  }
}

internal suspend fun dispatchReminderAction(
  action: String?,
  dueAtIso: String?,
  coordinator: ReminderCoordinator,
): Boolean {
  val dueAt = ReminderIntents.parseDueAt(dueAtIso) ?: return false
  return when (action) {
    ReminderIntents.ACTION_TAKE_ALL -> {
      coordinator.onTakeAll(dueAt)
      true
    }
    ReminderIntents.ACTION_SKIP_ALL -> {
      coordinator.onSkipAll(dueAt)
      true
    }
    ReminderIntents.ACTION_SNOOZE -> {
      coordinator.onSnooze(dueAt)
      true
    }
    ReminderIntents.ACTION_DISMISSED -> {
      coordinator.onDismissed(dueAt)
      true
    }
    else -> false
  }
}
