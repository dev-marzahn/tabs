package dev.marzahn.tabs.ui.backup

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_cut_off_notice
import dev.marzahn.tabs.ui.resources.backup_cut_off_notice_retry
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BackupSaveSnackbarEffect(
  save: BackupSave,
  snackbarHostState: SnackbarHostState,
  onAcknowledge: () -> Unit,
) {
  val notice = when (save) {
    BackupSave.None, BackupSave.CleaningUpAfterStop, is BackupSave.InProgress -> return
    is BackupSave.Ended -> save.notice()
    is BackupSave.FromBeforeStop -> save.result.notice()
  }
  val message = joinedSentences(notice.sentences)
  if (notice.staysUntilClosed) {
    InFrontEffect(message) {
      snackbarHostState.showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Indefinite)
      onAcknowledge()
    }
  } else {
    PassingSnackbarEffect(message, snackbarHostState, onAcknowledge)
  }
}

private class SaveNotice(val sentences: List<StringResource>, val staysUntilClosed: Boolean)

private fun BackupSave.Result.notice(): SaveNotice = when (this) {
  is BackupSave.Saved -> SaveNotice(
    sentences = listOf(if (hasPassword) Res.string.backup_saved_with_password else Res.string.backup_saved),
    staysUntilClosed = false,
  )
  is BackupSave.NotSaved -> SaveNotice(
    sentences = remains.sentences(Res.string.backup_not_saved_notice, Res.string.backup_not_saved_notice_retry),
    staysUntilClosed = true,
  )
  is BackupSave.CutOff -> SaveNotice(
    sentences = remains.sentences(Res.string.backup_cut_off_notice, Res.string.backup_cut_off_notice_retry),
    staysUntilClosed = remains != SaveRemains(),
  )
}

@Composable
internal fun failedSaveExplanation(remains: SaveRemains): String = joinedSentences(
  listOfNotNull(
    Res.string.backup_replaced_file_gone.takeIf { remains.replacedFileIsGone },
    Res.string.backup_not_saved_body,
    when (remains.fileLeft) {
      FileLeft.Incomplete -> Res.string.backup_incomplete_file_left
      FileLeft.MaybeOlder -> Res.string.backup_older_file_left
      null -> null
    },
  ),
)

private fun SaveRemains.sentences(whatHappened: StringResource, retry: StringResource) = listOfNotNull(
  whatHappened,
  Res.string.backup_replaced_file_gone.takeIf { replacedFileIsGone },
  when (fileLeft) {
    FileLeft.Incomplete -> Res.string.backup_not_saved_notice_incomplete_file
    FileLeft.MaybeOlder -> Res.string.backup_not_saved_notice_older_file
    null -> retry
  },
)

@Composable
private fun joinedSentences(sentences: List<StringResource>): String =
  sentences.map { stringResource(it) }.joinToString(" ")
