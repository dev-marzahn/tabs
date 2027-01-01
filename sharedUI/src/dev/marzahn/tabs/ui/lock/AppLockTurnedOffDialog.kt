package dev.marzahn.tabs.ui.lock

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.MessageDialog
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.lock_turned_off_reason
import dev.marzahn.tabs.ui.resources.lock_turned_off_title
import dev.marzahn.tabs.ui.resources.lock_turned_off_what_to_do
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppLockTurnedOffDialog(onClose: () -> Unit) = MessageDialog(
  title = stringResource(Res.string.lock_turned_off_title),
  paragraphs = listOf(
    stringResource(Res.string.lock_turned_off_reason),
    stringResource(Res.string.lock_turned_off_what_to_do),
  ),
  onClose = onClose,
)
