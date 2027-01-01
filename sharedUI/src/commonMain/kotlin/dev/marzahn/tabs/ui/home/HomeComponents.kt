package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.ActionIcon
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.DoseMark
import dev.marzahn.tabs.ui.common.DoseRowCard
import dev.marzahn.tabs.ui.common.DoseStatusIcon
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.RowText
import dev.marzahn.tabs.ui.common.SegmentedRow
import dev.marzahn.tabs.ui.common.TimeGroupHeader
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.mark
import dev.marzahn.tabs.ui.common.rowStatusOf
import dev.marzahn.tabs.ui.common.segmentedRowColors
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_dose_cd_coming
import dev.marzahn.tabs.ui.resources.home_dose_cd_due
import dev.marzahn.tabs.ui.resources.home_dose_cd_missed
import dev.marzahn.tabs.ui.resources.home_dose_cd_skipped
import dev.marzahn.tabs.ui.resources.home_dose_cd_taken
import dev.marzahn.tabs.ui.resources.home_group_due_pill
import dev.marzahn.tabs.ui.resources.home_group_yesterday
import dev.marzahn.tabs.ui.resources.home_log_cd
import dev.marzahn.tabs.ui.resources.home_next_cd
import dev.marzahn.tabs.ui.resources.home_next_subtitle
import dev.marzahn.tabs.ui.resources.ic_home_add
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DoseGroupHeader(
  group: HomeDoseGroup,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  val timeText = formatClockTime(group.dueAt.time, is24Hour)
  val title = if (group.isYesterday) {
    stringResource(Res.string.home_group_yesterday, timeText)
  } else {
    timeText
  }
  TimeGroupHeader(
    title = title,
    hasDueDose = group.hasDueDose,
    duePillText = stringResource(Res.string.home_group_due_pill),
    modifier = modifier,
    dueTitleStyle = MaterialTheme.typography.headlineSmallEmphasized,
  )
}

@Composable
internal fun DoseRow(
  item: HomeDoseItem,
  shape: CornerBasedShape,
  is24Hour: Boolean,
  onClick: (HomeDoseItem) -> Unit,
) {
  DoseRowCard(
    text = doseRowText(item, is24Hour),
    mark = item.state.mark,
    status = rowStatusOf(item.state) { takenAt -> formatClockTime(takenAt.time, is24Hour) },
    shape = shape,
    interaction = RowInteraction.Click { onClick(item) },
    colors = if (item.state == DoseDisplayState.Due) dueRowColors() else segmentedRowColors(),
  )
}

@Composable
private fun doseRowText(item: HomeDoseItem, is24Hour: Boolean): RowText {
  val label = item.dose.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.dose.amount, item.dose.medication.unit)
  return RowText(
    label = label,
    subtitle = amountText,
    spoken = doseContentDescription(label, amountText, item.state, is24Hour),
  )
}

@Composable
private fun dueRowColors(): ListItemColors = segmentedRowColors(
  container = MaterialTheme.colorScheme.primaryContainer,
  label = MaterialTheme.colorScheme.onPrimaryContainer,
  subtitle = MaterialTheme.colorScheme.onPrimaryContainer,
)

@Composable
internal fun LogIntakeRow(
  label: String,
  subtitle: String,
  shape: CornerBasedShape,
  onClick: () -> Unit,
) {
  SegmentedRow(
    text = RowText(label, subtitle, stringResource(Res.string.home_log_cd, label, subtitle)),
    shape = shape,
    leadingIcon = { ActionIcon(Res.drawable.ic_home_add) },
    interaction = RowInteraction.Click(onClick = onClick),
  )
}

@Composable
internal fun NextDoseRow(
  item: NextMedicationDose,
  today: LocalDate,
  shape: CornerBasedShape,
  is24Hour: Boolean,
) {
  val label = item.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.amount, item.medication.unit)
  val whenText = formatNextDoseWhen(item.dueAt, today, is24Hour)
  val subtitle = stringResource(Res.string.home_next_subtitle, amountText, whenText)
  val description = stringResource(Res.string.home_next_cd, label, amountText, whenText)

  SegmentedRow(
    text = RowText(label, subtitle, description, hasTabularSubtitle = true),
    shape = shape,
    leadingIcon = { DoseStatusIcon(DoseMark.Coming) },
  )
}

@Composable
private fun doseContentDescription(
  label: String,
  amountText: String,
  state: DoseDisplayState,
  is24Hour: Boolean,
): String =
  when (state) {
    is DoseDisplayState.Taken -> stringResource(
      Res.string.home_dose_cd_taken,
      label,
      amountText,
      formatClockTime(state.takenAt.time, is24Hour),
    )
    DoseDisplayState.Skipped -> stringResource(Res.string.home_dose_cd_skipped, label, amountText)
    DoseDisplayState.Missed -> stringResource(Res.string.home_dose_cd_missed, label, amountText)
    DoseDisplayState.Due -> stringResource(Res.string.home_dose_cd_due, label, amountText)
    DoseDisplayState.Coming -> stringResource(Res.string.home_dose_cd_coming, label, amountText)
  }
