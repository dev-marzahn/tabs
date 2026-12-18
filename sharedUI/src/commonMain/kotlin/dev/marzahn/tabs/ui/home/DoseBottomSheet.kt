package dev.marzahn.tabs.ui.home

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_skipped
import dev.marzahn.tabs.ui.resources.home_sheet_change_to_taken
import dev.marzahn.tabs.ui.resources.home_sheet_clear_answer
import dev.marzahn.tabs.ui.resources.home_sheet_clear_makes_missed
import dev.marzahn.tabs.ui.resources.home_sheet_due_missed
import dev.marzahn.tabs.ui.resources.home_sheet_due_today
import dev.marzahn.tabs.ui.resources.home_sheet_due_yesterday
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
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_cancel
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_confirm
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_title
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DoseBottomSheet(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onSelectTakenTime: (LocalTime) -> Unit,
  onTake: () -> Unit,
  onSkip: () -> Unit,
  onClearAnswer: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showTimePicker by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    shape = MaterialTheme.shapes.extraLarge.copy(
      bottomStart = ZeroCornerSize,
      bottomEnd = ZeroCornerSize,
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier,
  ) {
    DoseSheetContent(
      sheet = sheet,
      is24Hour = is24Hour,
      onSelectTakenDate = onSelectTakenDate,
      onOpenTimePicker = { showTimePicker = true },
      onTake = onTake,
      onSkip = onSkip,
      onClearAnswer = onClearAnswer,
    )
  }

  if (showTimePicker) {
    TakenTimePickerDialog(
      initialTime = sheet.selectedTakenAt,
      is24Hour = is24Hour,
      onConfirm = { picked ->
        showTimePicker = false
        onSelectTakenTime(picked)
      },
      onDismiss = { showTimePicker = false },
    )
  }
}

@Suppress("LongParameterList")
@Composable
private fun DoseSheetContent(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
  onSkip: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .navigationBarsPadding()
      .padding(start = spacing.extraExtraLarge, end = spacing.extraExtraLarge, bottom = spacing.extraExtraLarge),
  ) {
    DoseSheetHeader(item = sheet.item, is24Hour = is24Hour)
    Spacer(modifier = Modifier.height(spacing.extraLarge))

    when (val state = sheet.item.state) {
      DoseDisplayState.Due, DoseDisplayState.Coming -> UnansweredSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onSelectTakenDate = onSelectTakenDate,
        onOpenTimePicker = onOpenTimePicker,
        onSkip = onSkip,
        onTake = onTake,
      )
      DoseDisplayState.Missed -> MissedSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onOpenTimePicker = onOpenTimePicker,
        onTake = onTake,
      )
      is DoseDisplayState.Taken -> if (state.recordedAfterMissed) {
        RecordedAfterMissedSheetBody(
          takenAt = state.takenAt.time,
          is24Hour = is24Hour,
          onClearAnswer = onClearAnswer,
        )
      } else {
        TakenSheetBody(
          takenAt = state.takenAt.time,
          is24Hour = is24Hour,
          onSkip = onSkip,
          onClearAnswer = onClearAnswer,
        )
      }
      DoseDisplayState.Skipped -> SkippedSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onSelectTakenDate = onSelectTakenDate,
        onOpenTimePicker = onOpenTimePicker,
        onTake = onTake,
        onClearAnswer = onClearAnswer,
      )
    }
  }
}

@Composable
private fun DoseSheetHeader(item: HomeDoseItem, is24Hour: Boolean, modifier: Modifier = Modifier) {
  val dose = item.dose
  val subtitle = when {
    item.isYesterday -> Res.string.home_sheet_due_yesterday
    item.state == DoseDisplayState.Missed -> Res.string.home_sheet_due_missed
    else -> Res.string.home_sheet_due_today
  }
  Column(modifier = modifier) {
    Text(
      text = dose.medication.displayLabel(),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(TabsTheme.spacing.extraSmall))
    Text(
      text = stringResource(
        subtitle,
        formatAmountWithUnit(dose.amount, dose.medication.unit),
        formatClockTime(dose.scheduledAt.time, is24Hour),
      ),
      style = MaterialTheme.typography.bodyMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Suppress("LongParameterList")
@Composable
private fun UnansweredSheetBody(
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
      Button(
        onClick = onTake,
        enabled = !sheet.isLaterThanNow,
        shape = CircleShape,
        modifier = Modifier
          .weight(TAKE_BUTTON_WEIGHT)
          .heightIn(min = sizes.mainButtonHeight),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_home_check),
          contentDescription = null,
          modifier = Modifier.size(sizes.buttonIcon),
        )
        Spacer(modifier = Modifier.width(spacing.small))
        Text(text = stringResource(Res.string.home_sheet_take))
      }
    }
  }
}

@Composable
private fun MissedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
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
      Button(
        onClick = onTake,
        enabled = !sheet.isLaterThanNow,
        shape = CircleShape,
        modifier = Modifier
          .weight(TAKE_BUTTON_WEIGHT)
          .heightIn(min = sizes.mainButtonHeight),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_home_check),
          contentDescription = null,
          modifier = Modifier.size(sizes.buttonIcon),
        )
        Spacer(modifier = Modifier.width(spacing.small))
        Text(text = stringResource(Res.string.home_sheet_mark_taken))
      }
    }
  }
}

@Composable
private fun RecordedAfterMissedSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(Res.string.home_sheet_recorded_after_missed, formatClockTime(takenAt, is24Hour)),
      style = MaterialTheme.typography.titleMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(spacing.extraLarge))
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
private fun TakenSheetBody(
  takenAt: LocalTime,
  is24Hour: Boolean,
  onSkip: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val buttonHeight = TabsTheme.sizes.mainButtonHeight
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(Res.string.home_sheet_status_taken, formatClockTime(takenAt, is24Hour)),
      style = MaterialTheme.typography.titleMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    OutlinedButton(
      onClick = onSkip,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = buttonHeight),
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
private fun SkippedSheetBody(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  onTake: () -> Unit,
  onClearAnswer: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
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
    Button(
      onClick = onTake,
      enabled = !sheet.isLaterThanNow,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.mainButtonHeight),
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_home_check),
        contentDescription = null,
        modifier = Modifier.size(sizes.buttonIcon),
      )
      Spacer(modifier = Modifier.width(spacing.small))
      Text(text = stringResource(Res.string.home_sheet_change_to_taken))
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

  Box(modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = displayValue,
      onValueChange = {},
      readOnly = true,
      enabled = false,
      singleLine = true,
      isError = sheet.isLaterThanNow,
      shape = MaterialTheme.shapes.extraSmall,
      label = { Text(text = stringResource(Res.string.home_sheet_taken_at_label)) },
      trailingIcon = {
        Icon(
          painter = painterResource(Res.drawable.ic_home_clock),
          contentDescription = null,
        )
      },
      supportingText = {
        Text(
          text = supportingText,
          style = MaterialTheme.typography.bodySmall,
        )
      },
      textStyle = MaterialTheme.typography.bodyLarge.tabularFigures(),
      colors = OutlinedTextFieldDefaults.colors(
        disabledTextColor = MaterialTheme.colorScheme.onSurface,
        disabledBorderColor = if (sheet.isLaterThanNow) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.outline
        },
        disabledLabelColor = if (sheet.isLaterThanNow) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledSupportingTextColor = if (sheet.isLaterThanNow) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      ),
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TakenTimePickerDialog(
  initialTime: LocalTime,
  is24Hour: Boolean,
  onConfirm: (LocalTime) -> Unit,
  onDismiss: () -> Unit,
) {
  val pickerState = rememberTimePickerState(
    initialHour = initialTime.hour,
    initialMinute = initialTime.minute,
    is24Hour = is24Hour,
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(Res.string.home_sheet_time_picker_title)) },
    text = { TimePicker(state = pickerState) },
    confirmButton = {
      TextButton(onClick = { onConfirm(LocalTime(pickerState.hour, pickerState.minute)) }) {
        Text(text = stringResource(Res.string.home_sheet_time_picker_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(Res.string.home_sheet_time_picker_cancel))
      }
    },
  )
}
