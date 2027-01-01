package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_amount_not_scheduled
import dev.marzahn.tabs.ui.resources.history_amount_not_scheduled_archived
import dev.marzahn.tabs.ui.resources.history_unscheduled_cd
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnscheduledRow(
  medication: Medication,
  amount: Amount,
  takenAt: LocalDateTime,
  shape: CornerBasedShape,
  is24Hour: Boolean,
  showArchived: Boolean,
  interaction: RowInteraction,
) {
  val label = medication.displayLabel()
  val quantity = formatAmountWithUnit(amount, medication.unit)
  val time = formatClockTime(takenAt.time, is24Hour)
  val subtitle = if (showArchived && medication.isArchived) {
    Res.string.history_amount_not_scheduled_archived
  } else {
    Res.string.history_amount_not_scheduled
  }
  DoseRowCard(
    text = RowText(
      label = label,
      subtitle = stringResource(subtitle, quantity),
      spoken = stringResource(Res.string.history_unscheduled_cd, label, quantity, time),
    ),
    mark = DoseMark.Taken,
    status = takenRowStatus(time),
    shape = shape,
    interaction = interaction,
  )
}
