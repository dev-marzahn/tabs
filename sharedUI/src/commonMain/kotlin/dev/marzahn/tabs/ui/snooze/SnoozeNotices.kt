package dev.marzahn.tabs.ui.snooze

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime

class SnoozeNotice(val dueAt: LocalDateTime, val result: SnoozeResult) {
  val isFailure: Boolean
    get() = result is SnoozeResult.Failed
}

class SnoozeNotices {
  private val _unread = MutableStateFlow(emptyList<SnoozeNotice>())
  val unread: StateFlow<List<SnoozeNotice>> = _unread.asStateFlow()

  fun post(dueAt: LocalDateTime, result: SnoozeResult) =
    _unread.update { it.withoutReminderAt(dueAt) + SnoozeNotice(dueAt, result) }

  fun forget(dueAt: LocalDateTime) = _unread.update { it.withoutReminderAt(dueAt) }

  fun acknowledge(notice: SnoozeNotice) = _unread.update { it - notice }
}

internal fun List<SnoozeNotice>.nextToShow(): SnoozeNotice? = firstOrNull { !it.isFailure } ?: lastOrNull()

internal fun List<SnoozeNotice>.failuresOf(dueAt: LocalDateTime): List<SnoozeNotice> =
  filter { it.isFailure && it.dueAt == dueAt }

private fun List<SnoozeNotice>.withoutReminderAt(dueAt: LocalDateTime) = filterNot { it.dueAt == dueAt }
