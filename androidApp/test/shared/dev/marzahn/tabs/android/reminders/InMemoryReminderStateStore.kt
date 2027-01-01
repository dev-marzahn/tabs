package dev.marzahn.tabs.android.reminders

internal class InMemoryReminderStateStore : ReminderStateStore {
  var reminders: List<ActiveReminder> = emptyList()
  var isFull = false
  private var mark = RestoreMark()
  private var nextAlarm: ZonedInstant? = null
  private var takenOverChange: Int? = null

  override fun readAll(): List<ActiveReminder> = reminders

  override fun writeAll(reminders: List<ActiveReminder>) {
    this.reminders = reminders.toList()
  }

  override fun readMark(): RestoreMark = mark

  override fun writeMark(mark: RestoreMark) {
    this.mark = mark
  }

  override fun readNextAlarm(): ZonedInstant? = nextAlarm

  override fun writeNextAlarm(alarm: ZonedInstant?) {
    nextAlarm = alarm
  }

  override fun readTakenOverChange(): Int? = takenOverChange

  override fun writeTakenOverChange(changeId: Int) {
    takenOverChange = changeId
  }

  override suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>) {
    flush()
    writeMark(mark)
    writeAll(reminders)
  }

  override suspend fun flush() = check(!isFull) { "The storage is full" }
}
