package dev.marzahn.tabs.ui.intake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalTime

sealed interface IntakeOutcome {
  data class Logged(val medicationName: String, val takenAt: LocalTime) : IntakeOutcome
  data object Saved : IntakeOutcome
  data object Removed : IntakeOutcome
  data object Gone : IntakeOutcome
  data object Expired : IntakeOutcome
}

data class IntakeNotice(
  val id: Long,
  val outcome: IntakeOutcome,
)

class IntakeNoticeHolder {
  private var nextId = 1L
  private val _notice = MutableStateFlow<IntakeNotice?>(null)
  val notice: StateFlow<IntakeNotice?> = _notice.asStateFlow()

  fun post(outcome: IntakeOutcome) {
    _notice.value = IntakeNotice(id = nextId++, outcome = outcome)
  }

  fun consume(id: Long) {
    _notice.update { current -> if (current?.id == id) null else current }
  }
}
