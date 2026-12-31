package dev.marzahn.tabs.ui.snooze

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SnoozeNotice(val result: SnoozeResult)

class SnoozeNotices {
  private val _unread = MutableStateFlow<SnoozeNotice?>(null)
  val unread: StateFlow<SnoozeNotice?> = _unread.asStateFlow()

  fun post(result: SnoozeResult) {
    _unread.value = SnoozeNotice(result)
  }

  fun clear() {
    _unread.value = null
  }

  fun acknowledge(notice: SnoozeNotice) {
    _unread.compareAndSet(notice, null)
  }
}
