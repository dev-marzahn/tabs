package dev.marzahn.tabs.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.lock_turned_off_ok
import dev.marzahn.tabs.ui.resources.lock_turned_off_reason
import dev.marzahn.tabs.ui.resources.lock_turned_off_title
import dev.marzahn.tabs.ui.resources.lock_turned_off_what_to_do
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppLockTurnedOffDialog(onClose: () -> Unit) {
  AlertDialog(
    onDismissRequest = onClose,
    properties = DialogProperties(dismissOnClickOutside = false),
    title = { Text(stringResource(Res.string.lock_turned_off_title)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.large),
      ) {
        Text(stringResource(Res.string.lock_turned_off_reason))
        Text(stringResource(Res.string.lock_turned_off_what_to_do))
      }
    },
    confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.lock_turned_off_ok)) } },
  )
}
