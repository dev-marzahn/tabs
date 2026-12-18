package dev.marzahn.tabs.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.home.formatAmountWithUnit
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_amount_not_scheduled
import dev.marzahn.tabs.ui.resources.history_amount_not_scheduled_archived
import dev.marzahn.tabs.ui.resources.history_status_taken
import dev.marzahn.tabs.ui.resources.history_unscheduled_cd
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnscheduledRow(
  medication: Medication,
  amount: Amount,
  takenAt: LocalDateTime,
  shape: Shape,
  is24Hour: Boolean,
  showArchived: Boolean,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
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
    label = label,
    subtitle = stringResource(subtitle, quantity),
    description = stringResource(Res.string.history_unscheduled_cd, label, quantity, time),
    shape = shape,
    leadingIcon = { DoseStatusIcon(DoseDisplayState.Taken(takenAt)) },
    subtitleMaxLines = Int.MAX_VALUE,
    onClick = onClick,
    trailingStatus = {
      Text(
        text = stringResource(Res.string.history_status_taken, time),
        style = MaterialTheme.typography.labelMedium.tabularFigures(),
        color = MaterialTheme.colorScheme.secondary,
      )
    },
    modifier = modifier,
  )
}
