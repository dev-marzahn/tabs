package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.ui.snooze.SnoozeNotice

internal data class DoseAnswerCallbacks(
  val onNavigateToToday: () -> Unit,
  val onToggleExpand: (DoseRef) -> Unit,
  val onOpenTimePicker: () -> Unit,
  val onDismissTimePicker: () -> Unit,
  val onConfirmTakenTime: (Int, Int) -> Unit,
  val onEditAmount: (DoseRef?) -> Unit,
  val onConfirmAmount: (DoseRef, Amount) -> Unit,
  val onTake: (DoseRef) -> Unit,
  val onSkip: (DoseRef) -> Unit,
  val onTakeAll: () -> Unit,
  val onFailedAnswersSaid: (List<FailedAnswer>) -> Unit,
  val onSnooze: () -> Unit,
  val onAcknowledgeSnoozeFailure: (SnoozeNotice) -> Unit,
)
