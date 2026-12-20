package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_due_missed
import dev.marzahn.tabs.ui.resources.home_sheet_due_today
import dev.marzahn.tabs.ui.resources.home_sheet_due_yesterday
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_cancel
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_confirm
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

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
