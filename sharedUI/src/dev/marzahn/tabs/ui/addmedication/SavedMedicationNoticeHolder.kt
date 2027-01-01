package dev.marzahn.tabs.ui.addmedication

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime

data class SavedMedicationNotice(
  val id: Long,
  val medicationName: String,
  val nextDoseAt: LocalDateTime?,
  val reminderScheduled: Boolean = true,
  val isAsNeeded: Boolean = false,
)

class SavedMedicationNoticeHolder {
  private var nextId = 1L
  private val _notice = MutableStateFlow<SavedMedicationNotice?>(null)
  val notice: StateFlow<SavedMedicationNotice?> = _notice.asStateFlow()

  fun post(
    medicationName: String,
    nextDoseAt: LocalDateTime?,
    reminderScheduled: Boolean = true,
    isAsNeeded: Boolean = false,
  ) {
    val id = nextId++
    _notice.value = SavedMedicationNotice(
      id = id,
      medicationName = medicationName,
      nextDoseAt = nextDoseAt,
      reminderScheduled = reminderScheduled,
      isAsNeeded = isAsNeeded,
    )
  }

  fun markReminderScheduled(id: Long) {
    _notice.update { current ->
      if (current?.id == id) current.copy(reminderScheduled = true) else current
    }
  }

  fun consume(id: Long) {
    _notice.update { current -> if (current?.id == id) null else current }
  }
}
