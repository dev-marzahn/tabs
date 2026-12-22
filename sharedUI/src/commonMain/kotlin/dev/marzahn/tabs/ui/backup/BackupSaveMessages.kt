package dev.marzahn.tabs.ui.backup

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_incomplete_file_left
import dev.marzahn.tabs.ui.resources.backup_not_saved_body
import dev.marzahn.tabs.ui.resources.backup_not_saved_notice
import dev.marzahn.tabs.ui.resources.backup_not_saved_notice_incomplete_file
import dev.marzahn.tabs.ui.resources.backup_not_saved_notice_older_file
import dev.marzahn.tabs.ui.resources.backup_not_saved_notice_retry
import dev.marzahn.tabs.ui.resources.backup_older_file_left
import dev.marzahn.tabs.ui.resources.backup_replaced_file_gone
import dev.marzahn.tabs.ui.resources.backup_saved
import dev.marzahn.tabs.ui.resources.backup_saved_with_password
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BackupSaveSnackbarEffect(
  save: BackupSave,
  snackbarHostState: SnackbarHostState,
  onAcknowledge: () -> Unit,
) {
  when (save) {
    BackupSave.None, is BackupSave.InProgress -> Unit
    is BackupSave.Saved -> {
      val text = if (save.hasPassword) Res.string.backup_saved_with_password else Res.string.backup_saved
      PassingSnackbarEffect(stringResource(text), snackbarHostState, onAcknowledge)
    }
    is BackupSave.NotSaved -> {
      val message = joinedSentences(save.noticeSentences())
      InFrontEffect(message) {
        snackbarHostState.showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Indefinite)
        onAcknowledge()
      }
    }
  }
}

@Composable
internal fun PassingSnackbarEffect(message: String, snackbarHostState: SnackbarHostState, onAcknowledge: () -> Unit) {
  InFrontEffect(message) { lifecycle -> snackbarHostState.showPassingSnackbar(message, lifecycle, onAcknowledge) }
}

internal suspend fun SnackbarHostState.showPassingSnackbar(
  message: String,
  lifecycle: Lifecycle,
  onAcknowledge: () -> Unit,
) {
  var wasSeen = false
  try {
    while (!wasSeen) {
      lifecycle.withResumed {}
      showOnce(PassingSnackbarVisuals(message), lifecycle, onSeen = { wasSeen = true })
    }
  } finally {
    if (wasSeen) onAcknowledge()
  }
}

private suspend fun SnackbarHostState.showOnce(
  visuals: PassingSnackbarVisuals,
  lifecycle: Lifecycle,
  onSeen: () -> Unit,
) = coroutineScope {
  val watchingForItsTurn = launch {
    snapshotFlow { currentSnackbarData?.visuals }.first { it === visuals }
    lifecycle.withResumed(onSeen)
  }
  showSnackbar(visuals)
  watchingForItsTurn.cancel()
}

private class PassingSnackbarVisuals(override val message: String) : SnackbarVisuals {
  override val actionLabel: String? = null
  override val withDismissAction = false
  override val duration = SnackbarDuration.Short
}

@Composable
private fun InFrontEffect(message: String, show: suspend (Lifecycle) -> Unit) {
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val currentShow by rememberUpdatedState(show)
  LaunchedEffect(lifecycle, message) {
    lifecycle.withResumed {}
    currentShow(lifecycle)
  }
}

@Composable
internal fun failedSaveExplanation(save: BackupSave.NotSaved): String = joinedSentences(
  listOfNotNull(
    Res.string.backup_replaced_file_gone.takeIf { save.replacedFileIsGone },
    Res.string.backup_not_saved_body,
    when (save.fileLeft) {
      FileLeft.Incomplete -> Res.string.backup_incomplete_file_left
      FileLeft.MaybeOlder -> Res.string.backup_older_file_left
      null -> null
    },
  ),
)

private fun BackupSave.NotSaved.noticeSentences(): List<StringResource> = listOfNotNull(
  Res.string.backup_not_saved_notice,
  Res.string.backup_replaced_file_gone.takeIf { replacedFileIsGone },
  when (fileLeft) {
    FileLeft.Incomplete -> Res.string.backup_not_saved_notice_incomplete_file
    FileLeft.MaybeOlder -> Res.string.backup_not_saved_notice_older_file
    null -> Res.string.backup_not_saved_notice_retry
  },
)

@Composable
private fun joinedSentences(sentences: List<StringResource>): String =
  sentences.map { stringResource(it) }.joinToString(" ")
