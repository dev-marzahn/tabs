package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.DoseRowCard
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.RowText
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.mark
import dev.marzahn.tabs.ui.common.rowStatusOf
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
  shape: CornerBasedShape,
  is24Hour: Boolean,
  interaction: RowInteraction,
) {
  val medication = entry.dose.medication
  val label = medication.displayLabel()
  val baseAmount = formatAmountWithUnit(entry.dose.amount, medication.unit)
  val subtitle = if (medication.isArchived) {
    stringResource(Res.string.history_amount_archived, baseAmount)
  } else {
    baseAmount
  }
  val description = historyDoseContentDescription(label, subtitle, entry.state, doseDate, today, is24Hour)

  DoseRowCard(
    text = RowText(label, subtitle, description),
    mark = entry.state.mark,
    status = rowStatusOf(entry.state) { takenAt -> formatTakenLabelValue(takenAt, doseDate, today, is24Hour) },
    shape = shape,
    interaction = interaction,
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
