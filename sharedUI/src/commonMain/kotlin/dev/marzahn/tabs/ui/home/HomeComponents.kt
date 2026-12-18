package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.DoseRowCard
import dev.marzahn.tabs.ui.common.DoseStatusIcon
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.TimeGroupHeader
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_dose_cd_coming
import dev.marzahn.tabs.ui.resources.home_dose_cd_due
import dev.marzahn.tabs.ui.resources.home_dose_cd_missed
import dev.marzahn.tabs.ui.resources.home_dose_cd_skipped
import dev.marzahn.tabs.ui.resources.home_dose_cd_taken
import dev.marzahn.tabs.ui.resources.home_group_due_pill
import dev.marzahn.tabs.ui.resources.home_group_yesterday
import dev.marzahn.tabs.ui.common.UnscheduledRow
import dev.marzahn.tabs.ui.resources.home_log_cd
import dev.marzahn.tabs.ui.resources.home_next_cd
import dev.marzahn.tabs.ui.resources.home_next_subtitle
import dev.marzahn.tabs.ui.resources.home_status_missed
import dev.marzahn.tabs.ui.resources.home_status_skipped
import dev.marzahn.tabs.ui.resources.home_status_taken
import dev.marzahn.tabs.ui.resources.ic_home_add
import dev.marzahn.tabs.ui.resources.ic_home_pill_outline
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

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
  )
}

@Composable
internal fun DoseRow(
  item: HomeDoseItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val label = item.dose.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.dose.amount, item.dose.medication.unit)
  val description = doseContentDescription(label, amountText, item.state, is24Hour)

  DoseRowCard(
    label = label,
    subtitle = amountText,
    description = description,
    shape = shape,
    leadingIcon = { DoseStatusIcon(state = item.state) },
    subtitleMaxLines = 1,
    onClick = onClick,
    trailingStatus = { DoseTrailingStatus(state = item.state, is24Hour = is24Hour) },
    modifier = modifier,
  )
}

@Composable
private fun DoseTrailingStatus(
  state: DoseDisplayState,
  is24Hour: Boolean,
) {
  val spacing = TabsTheme.spacing
  when (state) {
    is DoseDisplayState.Taken -> Text(
      text = stringResource(Res.string.home_status_taken, formatClockTime(state.takenAt.time, is24Hour)),
      style = MaterialTheme.typography.labelMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.padding(start = spacing.medium),
    )
    DoseDisplayState.Skipped -> Text(
      text = stringResource(Res.string.home_status_skipped),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(start = spacing.medium),
    )
    DoseDisplayState.Missed -> Text(
      text = stringResource(Res.string.home_status_missed),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(start = spacing.medium),
    )
    DoseDisplayState.Due, DoseDisplayState.Coming -> Unit
  }
}

@Composable
internal fun UnscheduledIntakeRow(
  item: HomeUnscheduledItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  UnscheduledRow(
    medication = item.medication,
    amount = item.intake.amount,
    takenAt = item.takenAt,
    shape = shape,
    is24Hour = is24Hour,
    showArchived = false,
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
internal fun LogIntakeRow(
  label: String,
  subtitle: String,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  DoseRowCard(
    label = label,
    subtitle = subtitle,
    description = stringResource(Res.string.home_log_cd, label, subtitle),
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        icon = Res.drawable.ic_home_add,
      )
    },
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
internal fun NextDoseRow(
  item: NextMedicationDose,
  today: LocalDate,
  shape: Shape,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  val label = item.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.amount, item.medication.unit)
  val whenText = formatNextDoseWhen(item.dueAt, today, is24Hour)
  val subtitle = stringResource(Res.string.home_next_subtitle, amountText, whenText)
  val description = stringResource(Res.string.home_next_cd, label, amountText, whenText)

  DoseRowCard(
    label = label,
    subtitle = subtitle,
    description = description,
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_home_pill_outline,
      )
    },
    tabularSubtitle = true,
    modifier = modifier,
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
