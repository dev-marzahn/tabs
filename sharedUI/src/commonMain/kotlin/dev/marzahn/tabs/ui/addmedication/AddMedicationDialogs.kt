package dev.marzahn.tabs.ui.addmedication

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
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

@Composable
internal fun ScheduleTimePickerDialog(
  initialTime: LocalTime?,
  is24Hour: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (LocalTime) -> Unit,
) {
  TabsTimePickerDialog(
    title = stringResource(Res.string.add_medication_time_picker_title),
    initialTime = initialTime ?: LocalTime(DEFAULT_PICKER_HOUR, 0),
    is24Hour = is24Hour,
    confirmLabel = stringResource(Res.string.add_medication_picker_ok),
    cancelLabel = stringResource(Res.string.add_medication_picker_cancel),
    onDismiss = onDismiss,
    onConfirm = onConfirm,
  )
}

@Composable
internal fun ScheduleDatePickerDialog(
  initialDate: LocalDate,
  onDismiss: () -> Unit,
  onConfirm: (LocalDate) -> Unit,
) {
  TabsDatePickerDialog(
    initialDate = initialDate,
    confirmLabel = stringResource(Res.string.add_medication_picker_ok),
    cancelLabel = stringResource(Res.string.add_medication_picker_cancel),
    onDismiss = onDismiss,
    onConfirm = onConfirm,
  )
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
