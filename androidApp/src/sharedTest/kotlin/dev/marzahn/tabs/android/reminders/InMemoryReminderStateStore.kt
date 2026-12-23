package dev.marzahn.tabs.android.reminders

import kotlin.time.Instant

internal class InMemoryReminderStateStore : ReminderStateStore {
  var reminders: List<ActiveReminder> = emptyList()
  var isFull = false
  private var mark = RestoreMark()
  private var nextAlarm: Instant? = null

  override fun readAll(): List<ActiveReminder> = reminders

  override fun writeAll(reminders: List<ActiveReminder>) {
    this.reminders = reminders.toList()
  }

  override fun readMark(): RestoreMark = mark

  override fun writeMark(mark: RestoreMark) {
    this.mark = mark
  }

  override fun readNextAlarm(): Instant? = nextAlarm

  override fun writeNextAlarm(at: Instant?) {
    nextAlarm = at
  }

  override suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>) {
    flush()
    writeMark(mark)
    writeAll(reminders)
  }

  override suspend fun flush() = check(!isFull) { "The storage is full" }
}
