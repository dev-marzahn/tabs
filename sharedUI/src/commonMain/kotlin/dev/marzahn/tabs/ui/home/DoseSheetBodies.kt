package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.PickerField
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_skipped
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_taken
import dev.marzahn.tabs.ui.resources.home_sheet_clear_answer
import dev.marzahn.tabs.ui.resources.home_sheet_clear_makes_missed
import dev.marzahn.tabs.ui.resources.home_sheet_mark_taken
import dev.marzahn.tabs.ui.resources.home_sheet_missed_body
import dev.marzahn.tabs.ui.resources.home_sheet_recorded_after_missed
import dev.marzahn.tabs.ui.resources.home_sheet_skip
import dev.marzahn.tabs.ui.resources.home_sheet_status_skipped
import dev.marzahn.tabs.ui.resources.home_sheet_status_taken
import dev.marzahn.tabs.ui.resources.home_sheet_take
import dev.marzahn.tabs.ui.resources.home_sheet_taken_at_help
import dev.marzahn.tabs.ui.resources.home_sheet_taken_at_label
import dev.marzahn.tabs.ui.resources.home_sheet_taken_at_later_error
import dev.marzahn.tabs.ui.resources.home_sheet_taken_at_now
import dev.marzahn.tabs.ui.resources.home_sheet_taken_date_today
import dev.marzahn.tabs.ui.resources.home_sheet_taken_date_yesterday
import dev.marzahn.tabs.ui.resources.ic_home_check
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SKIP_BUTTON_WEIGHT = 0.38f
private const val TAKE_BUTTON_WEIGHT = 0.62f

@Suppress("LongParameterList")
@Composable
internal fun UnansweredSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onSkip: () -> Unit,
  onTake: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Column(modifier = Modifier.fillMaxWidth()) {
    TakenDateSelector(sheet = sheet, onSelectTakenDate = onSelectTakenDate)
    TakenAtField(sheet = sheet, is24Hour = is24Hour, onClick = onOpenTimePicker)
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
      OutlinedButton(
        onClick = onSkip,
        shape = CircleShape,
        modifier = Modifier
          .weight(SKIP_BUTTON_WEIGHT)
          .heightIn(min = sizes.mainButtonHeight),
      ) {
        Text(text = stringResource(Res.string.home_sheet_skip))
      }
      TakeButton(
        label = stringResource(Res.string.home_sheet_take),
        enabled = !sheet.isLaterThanNow,
        onClick = onTake,
        modifier = Modifier.weight(TAKE_BUTTON_WEIGHT),
      )
    }
  }
}

@Composable
internal fun MissedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(Res.string.home_sheet_missed_body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.large))
    TakenAtField(sheet = sheet, is24Hour = is24Hour, onClick = onOpenTimePicker)
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    Row(modifier = Modifier.fillMaxWidth()) {
      Spacer(modifier = Modifier.weight(SKIP_BUTTON_WEIGHT))
      TakeButton(
        label = stringResource(Res.string.home_sheet_mark_taken),
        enabled = !sheet.isLaterThanNow,
        onClick = onTake,
        modifier = Modifier.weight(TAKE_BUTTON_WEIGHT),
      )
    }
  }
}

@Composable
internal fun RecordedAfterMissedSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    TakenStatusHeader(
      text = stringResource(Res.string.home_sheet_recorded_after_missed, formatClockTime(takenAt, is24Hour)),
    )
    OutlinedButton(
      onClick = onClearAnswer,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = TabsTheme.sizes.mainButtonHeight),
    ) {
      Text(text = stringResource(Res.string.home_sheet_clear_answer))
    }
    Spacer(modifier = Modifier.height(spacing.small))
    Text(
      text = stringResource(Res.string.home_sheet_clear_makes_missed),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun TakenSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onSkip: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    TakenStatusHeader(
      text = stringResource(Res.string.home_sheet_status_taken, formatClockTime(takenAt, is24Hour)),
    )
    OutlinedButton(
      onClick = onSkip,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = TabsTheme.sizes.mainButtonHeight),
    ) {
      Text(text = stringResource(Res.string.home_sheet_change_to_skipped))
    }
    Spacer(modifier = Modifier.height(spacing.small))
    TextButton(
      onClick = onClearAnswer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(text = stringResource(Res.string.home_sheet_clear_answer))
    }
  }
}

@Suppress("LongParameterList")
@Composable
internal fun SkippedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(Res.string.home_sheet_status_skipped),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(spacing.large))
    TakenDateSelector(sheet = sheet, onSelectTakenDate = onSelectTakenDate)
    TakenAtField(sheet = sheet, is24Hour = is24Hour, onClick = onOpenTimePicker)
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    TakeButton(
      label = stringResource(Res.string.home_sheet_change_to_taken),
      enabled = !sheet.isLaterThanNow,
      onClick = onTake,
      modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(spacing.small))
    TextButton(
      onClick = onClearAnswer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(text = stringResource(Res.string.home_sheet_clear_answer))
    }
  }
}

@Composable
private fun TakenStatusHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleMedium.tabularFigures(),
    color = MaterialTheme.colorScheme.secondary,
    modifier = Modifier.padding(bottom = TabsTheme.spacing.extraLarge),
  )
}

@Composable
private fun TakeButton(
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sizes = TabsTheme.sizes
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    modifier = modifier.heightIn(min = sizes.mainButtonHeight),
  ) {
    Icon(
      painter = painterResource(Res.drawable.ic_home_check),
      contentDescription = null,
      modifier = Modifier.size(sizes.buttonIcon),
    )
    Spacer(modifier = Modifier.width(TabsTheme.spacing.small))
    Text(text = label)
  }
}

@Composable
private fun TakenDateSelector(
  sheet: DoseSheetState,
  onSelectTakenDate: (LocalDate) -> Unit,
) {
  if (!sheet.canPickYesterday) return
  val spacing = TabsTheme.spacing
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(bottom = spacing.medium),
    horizontalArrangement = Arrangement.spacedBy(spacing.small),
  ) {
    FilterChip(
      selected = sheet.selectedDate == sheet.yesterdayDate,
      onClick = { onSelectTakenDate(sheet.yesterdayDate) },
      label = { Text(text = stringResource(Res.string.home_sheet_taken_date_yesterday)) },
    )
    FilterChip(
      selected = sheet.selectedDate == sheet.todayDate,
      onClick = { onSelectTakenDate(sheet.todayDate) },
      label = { Text(text = stringResource(Res.string.home_sheet_taken_date_today)) },
    )
  }
}

@Composable
private fun TakenAtField(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val formattedTime = formatClockTime(sheet.selectedTakenAt, is24Hour)
  val displayValue = if (sheet.isNow) {
    stringResource(Res.string.home_sheet_taken_at_now, formattedTime)
  } else {
    formattedTime
  }
  val supportingText = if (sheet.isLaterThanNow) {
    stringResource(Res.string.home_sheet_taken_at_later_error)
  } else {
    stringResource(Res.string.home_sheet_taken_at_help)
  }

  PickerField(
    label = stringResource(Res.string.home_sheet_taken_at_label),
    value = displayValue,
    trailingIcon = Res.drawable.ic_home_clock,
    isError = sheet.isLaterThanNow,
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    supportingText = { Text(text = supportingText, style = MaterialTheme.typography.bodySmall) },
  )
}
