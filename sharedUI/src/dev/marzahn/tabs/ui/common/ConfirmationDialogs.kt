package dev.marzahn.tabs.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_cancel
import dev.marzahn.tabs.ui.resources.common_discard
import dev.marzahn.tabs.ui.resources.common_keep_editing
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DiscardConfirmation(title: String, body: String, onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
  ConfirmDialog(
    title = title,
    body = body,
    confirm = stringResource(Res.string.common_discard),
    cancel = stringResource(Res.string.common_keep_editing),
    onCancel = onKeepEditing,
    onConfirm = onDiscard,
  )
}

@Composable
internal fun ConfirmDialog(
  title: String,
  body: String,
  confirm: String,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
  cancel: String = stringResource(Res.string.common_cancel),
) {
  AlertDialog(
    onDismissRequest = onCancel,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { TabsButton(confirm, onConfirm, TabsButtonStyle.Text) },
    dismissButton = { TabsButton(cancel, onCancel, TabsButtonStyle.Text) },
  )
}
