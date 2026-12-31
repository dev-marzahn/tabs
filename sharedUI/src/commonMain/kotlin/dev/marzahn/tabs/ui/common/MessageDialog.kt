package dev.marzahn.tabs.ui.common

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
import dev.marzahn.tabs.ui.resources.common_ok
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MessageDialog(title: String, paragraphs: List<String>, onClose: () -> Unit) {
  AlertDialog(
    onDismissRequest = onClose,
    properties = DialogProperties(dismissOnClickOutside = false),
    title = { Text(title) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.large),
      ) {
        paragraphs.forEach { Text(it) }
      }
    },
    confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.common_ok)) } },
  )
}
