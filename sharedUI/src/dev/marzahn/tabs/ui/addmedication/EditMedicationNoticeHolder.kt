package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime

enum class EditAction { Saved, Archived, Deleted }

sealed interface EditMedicationNoticeKind {
  data class ChangedReminders(
    val action: EditAction,
    val medicationName: String,
    val remindersUpdated: Boolean = true,
    val nextDoseAt: LocalDateTime? = null,
  ) : EditMedicationNoticeKind

  data object Gone : EditMedicationNoticeKind
}

data class EditMedicationNotice(
  val id: Long,
  val kind: EditMedicationNoticeKind,
  val screen: TabsRoute = Medications,
)

class EditMedicationNoticeHolder {
  private var nextId = 1L
  private val _notices = MutableStateFlow<List<EditMedicationNotice>>(emptyList())
  val notices: StateFlow<List<EditMedicationNotice>> = _notices.asStateFlow()

  fun post(kind: EditMedicationNoticeKind) {
    val notice = EditMedicationNotice(id = nextId++, kind = kind)
    _notices.update { it + notice }
  }

  fun moveToToday() {
    _notices.update { queued -> queued.map { it.copy(screen = Home) } }
  }

  fun markRemindersUpdated(id: Long) {
    _notices.update { queued ->
      queued.map { notice ->
        val kind = notice.kind
        if (notice.id == id && kind is EditMedicationNoticeKind.ChangedReminders) {
          notice.copy(kind = kind.copy(remindersUpdated = true))
        } else {
          notice
        }
      }
    }
  }

  fun consume(id: Long) {
    _notices.update { queued -> queued.filterNot { it.id == id } }
  }
}
