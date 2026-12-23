package dev.marzahn.tabs.ui.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.common.ReminderSnackbarPrompt
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.home_reminders_set
import dev.marzahn.tabs.ui.resources.home_restored_reminders_not_set
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RestoredRemindersSnackbarEffect(
  notice: RestoredRemindersNotice?,
  snackbarHostState: SnackbarHostState,
  onRetry: suspend () -> Boolean,
  onDismiss: (RestoredRemindersNotice) -> Unit,
) {
  when (notice) {
    null -> Unit
    RestoredRemindersNotice.NotSet -> RemindersNotSetEffect(
      snackbarHostState = snackbarHostState,
      onRetry = onRetry,
      onClose = { onDismiss(RestoredRemindersNotice.NotSet) },
    )
    RestoredRemindersNotice.SetByRetry -> PassingSnackbarEffect(
      message = stringResource(Res.string.home_reminders_set),
      snackbarHostState = snackbarHostState,
      onAcknowledge = { onDismiss(RestoredRemindersNotice.SetByRetry) },
    )
  }
}

@Composable
private fun RemindersNotSetEffect(
  snackbarHostState: SnackbarHostState,
  onRetry: suspend () -> Boolean,
  onClose: () -> Unit,
) {
  val currentOnRetry by rememberUpdatedState(onRetry)
  val currentOnClose by rememberUpdatedState(onClose)
  val prompt = ReminderSnackbarPrompt.RetryableFailure(
    message = stringResource(Res.string.home_restored_reminders_not_set),
    retryLabel = stringResource(Res.string.common_retry),
  )
  LaunchedEffect(prompt) {
    while (snackbarHostState.showReminderSnackbar(prompt) == SnackbarResult.ActionPerformed) {
      if (currentOnRetry()) return@LaunchedEffect
    }
    currentOnClose()
  }
}
