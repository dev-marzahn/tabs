package dev.marzahn.tabs.android.reminders

internal class InMemoryReminderList : ReminderList {
  private var reminders: List<ListedReminder> = emptyList()

  override suspend fun read(): List<ListedReminder> = reminders

  override suspend fun write(reminders: List<ListedReminder>) {
    this.reminders = reminders
  }
}
