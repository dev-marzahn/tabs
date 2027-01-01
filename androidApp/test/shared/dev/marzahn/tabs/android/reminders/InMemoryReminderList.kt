package dev.marzahn.tabs.android.reminders

internal class InMemoryReminderList : ReminderList {
  var isFull = false
  private var listed = ListedReminders()

  override suspend fun read(): ListedReminders = listed

  override suspend fun write(listed: ListedReminders) {
    if (!isFull) this.listed = listed
  }
}
