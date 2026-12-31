package dev.marzahn.tabs.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_discard_confirm
import dev.marzahn.tabs.ui.resources.add_medication_discard_keep
import dev.marzahn.tabs.ui.resources.add_medication_picker_cancel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DiscardConfirmation(title: String, body: String, onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
  MedicationConfirmation(
    title = title,
    body = body,
    confirm = stringResource(Res.string.add_medication_discard_confirm),
    cancel = stringResource(Res.string.add_medication_discard_keep),
    onCancel = onKeepEditing,
    onConfirm = onDiscard,
  )
}

@Composable
internal fun MedicationConfirmation(
  title: String,
  body: String,
  confirm: String,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
  cancel: String = stringResource(Res.string.add_medication_picker_cancel),
) {
  AlertDialog(
    onDismissRequest = onCancel,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
    dismissButton = { TextButton(onClick = onCancel) { Text(cancel) } },
  )
}
