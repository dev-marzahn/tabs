package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import dev.marzahn.tabs.ui.common.ButtonHelp
import dev.marzahn.tabs.ui.common.PickerField
import dev.marzahn.tabs.ui.common.SkipTakeButtons
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonSize
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.WideTabsButton
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_skipped
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_taken
import dev.marzahn.tabs.ui.resources.home_sheet_clear_answer
import dev.marzahn.tabs.ui.resources.home_sheet_clear_makes_missed
import dev.marzahn.tabs.ui.resources.home_sheet_mark_taken
import dev.marzahn.tabs.ui.resources.home_sheet_missed_body
import dev.marzahn.tabs.ui.resources.home_sheet_recorded_after_missed
import dev.marzahn.tabs.ui.resources.home_sheet_status_skipped
import dev.marzahn.tabs.ui.resources.home_sheet_status_taken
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Suppress("LongParameterList")
@Composable
internal fun ColumnScope.UnansweredSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onSkip: () -> Unit,
  onTake: () -> Unit,
) {
  TakenDateSelector(sheet, onSelectTakenDate)
  TakenAtField(sheet, is24Hour, onOpenTimePicker)
  SkipTakeButtons(
    onSkip = onSkip,
    onTake = onTake,
    takeStyle = TabsButtonStyle.Filled,
    takeIcon = Res.drawable.ic_home_check,
    takeEnabled = !sheet.isLaterThanNow,
  )
}

@Composable
internal fun ColumnScope.MissedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
) {
  SheetIntro(
    text = Res.string.home_sheet_missed_body,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurface,
  )
  TakenAtField(sheet, is24Hour, onOpenTimePicker)
  TakeButton(Res.string.home_sheet_mark_taken, sheet, onTake, Modifier.align(Alignment.End))
}

@Composable
internal fun ColumnScope.RecordedAfterMissedSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onClearAnswer: () -> Unit,
) {
  TakenStatus(Res.string.home_sheet_recorded_after_missed, takenAt, is24Hour)
  WideTabsButton(stringResource(Res.string.home_sheet_clear_answer), onClearAnswer, TabsButtonStyle.Outlined)
  ButtonHelp(stringResource(Res.string.home_sheet_clear_makes_missed))
}

@Composable
internal fun ColumnScope.TakenSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onSkip: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  TakenStatus(Res.string.home_sheet_status_taken, takenAt, is24Hour)
  WideTabsButton(stringResource(Res.string.home_sheet_change_to_skipped), onSkip, TabsButtonStyle.Outlined)
  ClearAnswerTextButton(onClearAnswer)
}

@Suppress("LongParameterList")
@Composable
internal fun ColumnScope.SkippedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  SheetIntro(
    text = Res.string.home_sheet_status_skipped,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  TakenDateSelector(sheet, onSelectTakenDate)
  TakenAtField(sheet, is24Hour, onOpenTimePicker)
  TakeButton(Res.string.home_sheet_change_to_taken, sheet, onTake, Modifier.fillMaxWidth())
  ClearAnswerTextButton(onClearAnswer)
}

@Composable
private fun SheetIntro(text: StringResource, style: TextStyle, color: Color) {
  Text(
    text = stringResource(text),
    style = style,
    color = color,
    modifier = Modifier.padding(bottom = TabsTheme.spacing.large),
  )
}

@Composable
private fun TakenStatus(status: StringResource, takenAt: LocalTime, is24Hour: Boolean) {
  Text(
    text = stringResource(status, formatClockTime(takenAt, is24Hour)),
    style = MaterialTheme.typography.titleMedium.tabularFigures(),
    color = MaterialTheme.colorScheme.secondary,
    modifier = Modifier.padding(bottom = TabsTheme.spacing.extraLarge),
  )
}

@Composable
private fun TakeButton(
  label: StringResource,
  sheet: DoseSheetState,
  onTake: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TabsButton(
    label = stringResource(label),
    onClick = onTake,
    style = TabsButtonStyle.Filled,
    modifier = modifier,
    size = TabsButtonSize.Medium,
    icon = Res.drawable.ic_home_check,
    enabled = !sheet.isLaterThanNow,
  )
}

@Composable
private fun ColumnScope.ClearAnswerTextButton(onClearAnswer: () -> Unit) {
  Spacer(modifier = Modifier.height(TabsTheme.spacing.small))
  WideTabsButton(
    label = stringResource(Res.string.home_sheet_clear_answer),
    onClick = onClearAnswer,
    style = TabsButtonStyle.Text,
    size = TabsButtonSize.Small,
  )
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
    modifier = Modifier.fillMaxWidth().padding(bottom = TabsTheme.spacing.extraLarge),
    supportingText = supportingText,
  )
}
