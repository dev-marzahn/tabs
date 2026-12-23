package dev.marzahn.tabs.ui.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.logic.backup.DataInTabs
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.common.ReminderSnackbarPrompt
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.common.showUntilClosed
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.home_backup_restored_more
import dev.marzahn.tabs.ui.resources.home_backup_restored_one
import dev.marzahn.tabs.ui.resources.home_nothing_restored
import dev.marzahn.tabs.ui.resources.home_reminders_set
import dev.marzahn.tabs.ui.resources.home_restore_cut_off_reminders_not_set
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
    is RestoredRemindersNotice.NothingRestored -> {
      val message = stringResource(Res.string.home_nothing_restored)
      InFrontEffect(message) {
        snackbarHostState.showUntilClosed(message)
        onDismiss(notice)
      }
    }
    is RestoredRemindersNotice.NotSet -> RemindersNotSetEffect(
      message = notSetMessage(notice.data),
      snackbarHostState = snackbarHostState,
      onRetry = onRetry,
      onClose = { onDismiss(notice) },
    )
    RestoredRemindersNotice.SetByRetry -> PassingSnackbarEffect(
      message = stringResource(Res.string.home_reminders_set),
      snackbarHostState = snackbarHostState,
      onAcknowledge = { onDismiss(notice) },
    )
    is RestoredRemindersNotice.BackupRestored -> PassingSnackbarEffect(
      message = countStringResource(
        notice.medicationCount,
        one = Res.string.home_backup_restored_one,
        more = Res.string.home_backup_restored_more,
      ),
      snackbarHostState = snackbarHostState,
      onAcknowledge = { onDismiss(notice) },
    )
  }
}

@Composable
private fun notSetMessage(data: DataInTabs): String = stringResource(
  when (data) {
    DataInTabs.Restored -> Res.string.home_restored_reminders_not_set
    DataInTabs.FromBeforeTheRestore -> Res.string.home_restore_cut_off_reminders_not_set
  },
)

@Composable
private fun RemindersNotSetEffect(
  message: String,
  snackbarHostState: SnackbarHostState,
  onRetry: suspend () -> Boolean,
  onClose: () -> Unit,
) {
  val currentOnRetry by rememberUpdatedState(onRetry)
  val currentOnClose by rememberUpdatedState(onClose)
  val prompt = ReminderSnackbarPrompt.RetryableFailure(
    message = message,
    retryLabel = stringResource(Res.string.common_retry),
  )
  LaunchedEffect(prompt) {
    while (snackbarHostState.showReminderSnackbar(prompt) == SnackbarResult.ActionPerformed) {
      if (currentOnRetry()) return@LaunchedEffect
    }
    currentOnClose()
  }
}
