package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.TABULAR_FIGURES
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.home.formatAmountWithUnit
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_missed_sheet_clear_answer
import dev.marzahn.tabs.ui.resources.history_missed_sheet_clear_help
import dev.marzahn.tabs.ui.resources.history_missed_sheet_date_label
import dev.marzahn.tabs.ui.resources.history_missed_sheet_date_time_help
import dev.marzahn.tabs.ui.resources.history_missed_sheet_due_day
import dev.marzahn.tabs.ui.resources.history_missed_sheet_due_today
import dev.marzahn.tabs.ui.resources.history_missed_sheet_later_error
import dev.marzahn.tabs.ui.resources.history_missed_sheet_mark_taken
import dev.marzahn.tabs.ui.resources.history_missed_sheet_prompt
import dev.marzahn.tabs.ui.resources.history_missed_sheet_taken_at_help
import dev.marzahn.tabs.ui.resources.history_missed_sheet_taken_at_label
import dev.marzahn.tabs.ui.resources.history_missed_sheet_taken_at_now
import dev.marzahn.tabs.ui.resources.history_missed_sheet_taken_other_day
import dev.marzahn.tabs.ui.resources.history_missed_sheet_taken_same_day
import dev.marzahn.tabs.ui.resources.history_missed_sheet_time_label
import dev.marzahn.tabs.ui.resources.history_picker_cancel
import dev.marzahn.tabs.ui.resources.history_picker_ok
import dev.marzahn.tabs.ui.resources.history_time_picker_title
import dev.marzahn.tabs.ui.resources.ic_history_calendar_today
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryMissedSheet(
  sheet: MissedDoseSheetState,
  today: LocalDate,
  is24Hour: Boolean,
  actions: MissedSheetActions,
  modifier: Modifier = Modifier,
) {
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = actions.onDismiss,
    shape = MaterialTheme.shapes.extraLarge.copy(
      bottomStart = ZeroCornerSize,
      bottomEnd = ZeroCornerSize,
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier,
  ) {
    MissedSheetContent(
      sheet = sheet,
      today = today,
      is24Hour = is24Hour,
      onOpenDatePicker = { showDatePicker = true },
      onOpenTimePicker = { showTimePicker = true },
      onConfirmTake = actions.onConfirmTake,
      onClearAnswer = actions.onClearAnswer,
    )
  }

  if (sheet is MissedDoseSheetState.MarkTaken) {
    if (showDatePicker) {
      TabsDatePickerDialog(
        initialDate = sheet.selectedDate,
        confirmLabel = stringResource(Res.string.history_picker_ok),
        cancelLabel = stringResource(Res.string.history_picker_cancel),
        minDate = sheet.doseDate,
        maxDate = today,
        onDismiss = { showDatePicker = false },
        onConfirm = { picked ->
          showDatePicker = false
          actions.onSelectDate(picked)
        },
      )
    }
    if (showTimePicker) {
      TabsTimePickerDialog(
        title = stringResource(Res.string.history_time_picker_title),
        initialTime = sheet.selectedTime,
        is24Hour = is24Hour,
        confirmLabel = stringResource(Res.string.history_picker_ok),
        cancelLabel = stringResource(Res.string.history_picker_cancel),
        onDismiss = { showTimePicker = false },
        onConfirm = { picked ->
          showTimePicker = false
          actions.onSelectTime(picked)
        },
      )
    }
  }
}

@Composable
private fun MissedSheetContent(
  sheet: MissedDoseSheetState,
  today: LocalDate,
  is24Hour: Boolean,
  onOpenDatePicker: () -> Unit,
  onOpenTimePicker: () -> Unit,
  onConfirmTake: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val dose = sheet.dose
  val amountText = formatAmountWithUnit(dose.amount, dose.medication.unit)
  val dueTimeText = formatClockTime(dose.scheduledAt.time, is24Hour)
  val subtitle = if (sheet.isToday) {
    stringResource(Res.string.history_missed_sheet_due_today, amountText, dueTimeText)
  } else {
    stringResource(
      Res.string.history_missed_sheet_due_day,
      amountText,
      formatWeekdayShortDate(sheet.doseDate),
      dueTimeText,
    )
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .navigationBarsPadding()
      .padding(start = spacing.extraExtraLarge, end = spacing.extraExtraLarge, bottom = spacing.extraExtraLarge),
  ) {
    Text(
      text = dose.medication.displayLabel(),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.extraSmall))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(spacing.large))

    when (sheet) {
      is MissedDoseSheetState.MarkTaken -> MarkMissedTakenBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onOpenDatePicker = onOpenDatePicker,
        onOpenTimePicker = onOpenTimePicker,
        onConfirmTake = onConfirmTake,
      )
      is MissedDoseSheetState.RecordedAfterMissed -> RecordedAfterMissedBody(
        sheet = sheet,
        today = today,
        is24Hour = is24Hour,
        onClearAnswer = onClearAnswer,
      )
    }
  }
}

@Composable
private fun MarkMissedTakenBody(
  sheet: MissedDoseSheetState.MarkTaken,
  is24Hour: Boolean,
  onOpenDatePicker: () -> Unit,
  onOpenTimePicker: () -> Unit,
  onConfirmTake: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(Res.string.history_missed_sheet_prompt),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.large))

    if (sheet.isToday) {
      TodayTakenAtInput(sheet = sheet, is24Hour = is24Hour, onOpenTimePicker = onOpenTimePicker)
    } else {
      PastDayDateTimeInputs(
        sheet = sheet,
        is24Hour = is24Hour,
        onOpenDatePicker = onOpenDatePicker,
        onOpenTimePicker = onOpenTimePicker,
      )
    }

    Spacer(modifier = Modifier.height(spacing.extraLarge))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      Button(
        onClick = onConfirmTake,
        enabled = !sheet.isLaterThanNow,
        shape = CircleShape,
        modifier = Modifier.heightIn(min = sizes.mainButtonHeight),
      ) {
        Text(text = stringResource(Res.string.history_missed_sheet_mark_taken))
      }
    }
  }
}

@Composable
private fun TodayTakenAtInput(
  sheet: MissedDoseSheetState.MarkTaken,
  is24Hour: Boolean,
  onOpenTimePicker: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val formattedTime = formatClockTime(sheet.selectedTime, is24Hour)
  val value = if (sheet.isNow) {
    stringResource(Res.string.history_missed_sheet_taken_at_now, formattedTime)
  } else {
    formattedTime
  }
  val supporting = if (sheet.isLaterThanNow) {
    stringResource(Res.string.history_missed_sheet_later_error)
  } else {
    stringResource(Res.string.history_missed_sheet_taken_at_help)
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    PickerField(
      label = stringResource(Res.string.history_missed_sheet_taken_at_label),
      value = value,
      trailingIcon = Res.drawable.ic_home_clock,
      isError = sheet.isLaterThanNow,
      onClick = onOpenTimePicker,
      modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(spacing.extraSmall))
    FieldSupportingText(text = supporting, isError = sheet.isLaterThanNow)
  }
}

@Composable
private fun PastDayDateTimeInputs(
  sheet: MissedDoseSheetState.MarkTaken,
  is24Hour: Boolean,
  onOpenDatePicker: () -> Unit,
  onOpenTimePicker: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val stackFields = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  val dateValue = formatShortDate(sheet.selectedDate)
  val timeValue = formatClockTime(sheet.selectedTime, is24Hour)
  val supporting = if (sheet.isLaterThanNow) {
    stringResource(Res.string.history_missed_sheet_later_error)
  } else {
    stringResource(Res.string.history_missed_sheet_date_time_help)
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    if (stackFields) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
      ) {
        PickerField(
          label = stringResource(Res.string.history_missed_sheet_date_label),
          value = dateValue,
          trailingIcon = Res.drawable.ic_history_calendar_today,
          isError = sheet.isLaterThanNow,
          onClick = onOpenDatePicker,
          modifier = Modifier.fillMaxWidth(),
        )
        PickerField(
          label = stringResource(Res.string.history_missed_sheet_time_label),
          value = timeValue,
          trailingIcon = Res.drawable.ic_home_clock,
          isError = sheet.isLaterThanNow,
          onClick = onOpenTimePicker,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
      ) {
        PickerField(
          label = stringResource(Res.string.history_missed_sheet_date_label),
          value = dateValue,
          trailingIcon = Res.drawable.ic_history_calendar_today,
          isError = sheet.isLaterThanNow,
          onClick = onOpenDatePicker,
          modifier = Modifier.weight(1f),
        )
        PickerField(
          label = stringResource(Res.string.history_missed_sheet_time_label),
          value = timeValue,
          trailingIcon = Res.drawable.ic_home_clock,
          isError = sheet.isLaterThanNow,
          onClick = onOpenTimePicker,
          modifier = Modifier.weight(1f),
        )
      }
    }
    Spacer(modifier = Modifier.height(spacing.extraSmall))
    FieldSupportingText(text = supporting, isError = sheet.isLaterThanNow)
  }
}

@Composable
private fun FieldSupportingText(
  text: String,
  isError: Boolean,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = TabsTheme.spacing.large),
  )
}

@Composable
private fun RecordedAfterMissedBody(
  sheet: MissedDoseSheetState.RecordedAfterMissed,
  today: LocalDate,
  is24Hour: Boolean,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val doseDate = sheet.doseDate
  val timeText = formatClockTime(sheet.takenAt.time, is24Hour)
  val statusText = if (sheet.takenAt.date == doseDate) {
    stringResource(Res.string.history_missed_sheet_taken_same_day, timeText)
  } else {
    stringResource(
      Res.string.history_missed_sheet_taken_other_day,
      formatShortDayMonth(sheet.takenAt.date, today),
      timeText,
    )
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = statusText,
      style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
      color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    OutlinedButton(
      onClick = onClearAnswer,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.mainButtonHeight),
    ) {
      Text(text = stringResource(Res.string.history_missed_sheet_clear_answer))
    }
    Spacer(modifier = Modifier.height(spacing.small))
    Text(
      text = stringResource(Res.string.history_missed_sheet_clear_help),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun PickerField(
  label: String,
  value: String,
  trailingIcon: DrawableResource,
  isError: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier) {
    OutlinedTextField(
      value = value,
      onValueChange = {},
      readOnly = true,
      enabled = false,
      singleLine = true,
      isError = isError,
      shape = MaterialTheme.shapes.extraSmall,
      label = { Text(text = label) },
      trailingIcon = {
        Icon(
          painter = painterResource(trailingIcon),
          contentDescription = null,
        )
      },
      textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
      colors = OutlinedTextFieldDefaults.colors(
        disabledTextColor = MaterialTheme.colorScheme.onSurface,
        disabledBorderColor = if (isError) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.outline
        },
        disabledLabelColor = if (isError) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick),
    )
  }
}
