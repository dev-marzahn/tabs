package dev.marzahn.tabs.android.reminders

internal class InMemoryReminderStateStore : ReminderStateStore {
  var reminders: List<ActiveReminder> = emptyList()
  var isFull = false
  private var mark = RestoreMark()

  override fun readAll(): List<ActiveReminder> = reminders

  override fun writeAll(reminders: List<ActiveReminder>) {
    this.reminders = reminders.toList()
  }

  override fun readMark(): RestoreMark = mark

  override fun writeMark(mark: RestoreMark) {
    this.mark = mark
  }

  override suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>) {
    check(!isFull) { "The storage is full" }
    writeMark(mark)
    writeAll(reminders)
  }
}
