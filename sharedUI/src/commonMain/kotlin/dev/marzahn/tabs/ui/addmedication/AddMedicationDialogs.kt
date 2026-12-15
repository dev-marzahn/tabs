package dev.marzahn.tabs.ui.addmedication

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_discard_body
import dev.marzahn.tabs.ui.resources.add_medication_discard_confirm
import dev.marzahn.tabs.ui.resources.add_medication_discard_keep
import dev.marzahn.tabs.ui.resources.add_medication_discard_title
import dev.marzahn.tabs.ui.resources.add_medication_picker_cancel
import dev.marzahn.tabs.ui.resources.add_medication_picker_ok
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_PICKER_HOUR = 8
private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleTimePickerDialog(
  initialTime: LocalTime?,
  is24Hour: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (LocalTime) -> Unit,
) {
  val pickerState = rememberTimePickerState(
    initialHour = initialTime?.hour ?: DEFAULT_PICKER_HOUR,
    initialMinute = initialTime?.minute ?: 0,
    is24Hour = is24Hour,
  )
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.add_medication_time_picker_title)) },
    text = { TimePicker(state = pickerState) },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(LocalTime(pickerState.hour, pickerState.minute)) },
      ) {
        Text(stringResource(Res.string.add_medication_picker_ok))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(Res.string.add_medication_picker_cancel))
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleDatePickerDialog(
  initialDate: LocalDate,
  onDismiss: () -> Unit,
  onConfirm: (LocalDate) -> Unit,
) {
  val pickerState = rememberDatePickerState(
    initialSelectedDateMillis = initialDate.toEpochDays() * MILLIS_PER_DAY,
  )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          val selectedMillis = pickerState.selectedDateMillis
          if (selectedMillis != null) {
            onConfirm(LocalDate.fromEpochDays(selectedMillis / MILLIS_PER_DAY))
          }
        },
      ) {
        Text(stringResource(Res.string.add_medication_picker_ok))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(Res.string.add_medication_picker_cancel))
      }
    },
  ) {
    DatePicker(state = pickerState)
  }
}

@Composable
internal fun DiscardMedicationDialog(
  onKeepEditing: () -> Unit,
  onDiscard: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onKeepEditing,
    title = { Text(stringResource(Res.string.add_medication_discard_title)) },
    text = { Text(stringResource(Res.string.add_medication_discard_body)) },
    confirmButton = {
      TextButton(onClick = onDiscard) {
        Text(stringResource(Res.string.add_medication_discard_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onKeepEditing) {
        Text(stringResource(Res.string.add_medication_discard_keep))
      }
    },
  )
}
