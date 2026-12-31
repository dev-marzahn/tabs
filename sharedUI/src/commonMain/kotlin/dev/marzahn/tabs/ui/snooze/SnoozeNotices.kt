package dev.marzahn.tabs.ui.snooze

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDateTime

class SnoozeNotice(val dueAt: LocalDateTime, val result: SnoozeResult) {
  fun isFailureOf(reminderDueAt: LocalDateTime): Boolean =
    dueAt == reminderDueAt && result is SnoozeResult.Failed
}

class SnoozeNotices {
  private val _unread = MutableStateFlow<SnoozeNotice?>(null)
  val unread: StateFlow<SnoozeNotice?> = _unread.asStateFlow()

  fun post(dueAt: LocalDateTime, result: SnoozeResult) {
    _unread.value = SnoozeNotice(dueAt, result)
  }

  fun clear() {
    _unread.value = null
  }

  fun acknowledge(notice: SnoozeNotice) {
    _unread.compareAndSet(notice, null)
  }
}
