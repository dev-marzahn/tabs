package dev.marzahn.tabs.logic.reminders

fun interface ShownReminders {
  suspend fun refresh()
}

suspend fun ShownReminders.tryRefresh(): Boolean = succeeds { refresh() }
