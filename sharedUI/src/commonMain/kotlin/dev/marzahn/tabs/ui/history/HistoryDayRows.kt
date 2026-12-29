package dev.marzahn.tabs.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.DoseRowCard
import dev.marzahn.tabs.ui.common.DoseStatusIcon
import dev.marzahn.tabs.ui.common.DoseStatusLabel
import dev.marzahn.tabs.ui.common.UnscheduledRow
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_amount_archived
import dev.marzahn.tabs.ui.resources.history_dose_cd_coming
import dev.marzahn.tabs.ui.resources.history_dose_cd_due
import dev.marzahn.tabs.ui.resources.history_dose_cd_missed
import dev.marzahn.tabs.ui.resources.history_dose_cd_skipped
import dev.marzahn.tabs.ui.resources.history_dose_cd_taken
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Suppress("LongParameterList")
@Composable
internal fun HistoryDoseRow(
  entry: HistoryEntry.ScheduledDose,
  doseDate: LocalDate,
  today: LocalDate,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val label = entry.dose.medication.displayLabel()
  val baseAmount = formatAmountWithUnit(entry.dose.amount, entry.dose.medication.unit)
  val subtitle = if (entry.dose.medication.isArchived) {
    stringResource(Res.string.history_amount_archived, baseAmount)
  } else {
    baseAmount
  }
  val description = historyDoseContentDescription(label, subtitle, entry.state, doseDate, today, is24Hour)

  DoseRowCard(
    label = label,
    subtitle = subtitle,
    description = description,
    shape = shape,
    leadingIcon = { DoseStatusIcon(state = entry.state) },
    onClick = if (entry.canOpenSheet) onClick else null,
    trailingStatus = { placement ->
      DoseStatusLabel(
        state = entry.state,
        formatTakenAt = { takenAt -> formatTakenLabelValue(takenAt, doseDate, today, is24Hour) },
        modifier = placement,
      )
    },
    modifier = modifier,
  )
}

@Composable
internal fun HistoryUnscheduledRow(
  entry: HistoryEntry.Unscheduled,
  shape: Shape,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  UnscheduledRow(
    medication = entry.medication,
    amount = entry.amount,
    takenAt = entry.takenAt,
    shape = shape,
    is24Hour = is24Hour,
    showArchived = true,
    onClick = null,
    modifier = modifier,
  )
}

@Suppress("LongParameterList")
@Composable
private fun historyDoseContentDescription(
  label: String,
  amountText: String,
  state: DoseDisplayState,
  doseDate: LocalDate,
  today: LocalDate,
  is24Hour: Boolean,
): String =
  when (state) {
    is DoseDisplayState.Taken -> stringResource(
      Res.string.history_dose_cd_taken,
      label,
      amountText,
      formatTakenLabelValue(state.takenAt, doseDate, today, is24Hour),
    )
    DoseDisplayState.Skipped -> stringResource(Res.string.history_dose_cd_skipped, label, amountText)
    DoseDisplayState.Missed -> stringResource(Res.string.history_dose_cd_missed, label, amountText)
    DoseDisplayState.Due -> stringResource(Res.string.history_dose_cd_due, label, amountText)
    DoseDisplayState.Coming -> stringResource(Res.string.history_dose_cd_coming, label, amountText)
  }
