package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.ui.snooze.InAppSnooze
import dev.marzahn.tabs.ui.snooze.SnoozeAvailability
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SnoozeStep { Idle, Running, SaidOnToday }

class DoseAnswerSnooze(
  private val availability: SnoozeAvailability,
  private val inAppSnooze: InAppSnooze,
  private val notices: SnoozeNotices,
) {
  private val _step = MutableStateFlow(SnoozeStep.Idle)
  val step: StateFlow<SnoozeStep> = _step.asStateFlow()

  val leavesButtonsActive: Boolean
    get() = _step.value == SnoozeStep.Idle

  fun canSnooze(statuses: List<DoseStatus>): Boolean = availability.canSnooze(statuses)

  fun start() {
    _step.value = SnoozeStep.Running
    notices.clear()
  }

  suspend fun finish(request: SnoozeRequest, showAnswers: suspend () -> Unit) {
    val result = inAppSnooze.snooze(request)
    if (result is SnoozeResult.AlreadyAnswered) showAnswers() else notices.post(request.dueAt, result)
    _step.value = when (result) {
      is SnoozeResult.AlreadyAnswered, is SnoozeResult.Failed -> SnoozeStep.Idle
      is SnoozeResult.TooLate, is SnoozeResult.Snoozed -> SnoozeStep.SaidOnToday
    }
  }
}
