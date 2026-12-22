package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupNotSavedException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface BackupSave {
  data object None : BackupSave

  data class InProgress(val form: SaveBackupForm) : BackupSave

  data class Saved(val hasPassword: Boolean) : BackupSave

  data class NotSaved(val replacedFileIsGone: Boolean, val fileLeft: FileLeft?) : BackupSave
}

enum class FileLeft { Incomplete, MaybeOlder }

class BackupSaver(private val backupFiles: BackupFiles) {
  private val scopeOutlivingTheForm = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _save = MutableStateFlow<BackupSave>(BackupSave.None)
  val save: StateFlow<BackupSave> = _save.asStateFlow()

  fun start(form: SaveBackupForm, destination: BackupDestination) {
    _save.value = BackupSave.InProgress(form)
    scopeOutlivingTheForm.launch { _save.value = saveTo(destination, form.passwordToUse) }
  }

  fun acknowledgeResult() {
    _save.update { if (it is BackupSave.InProgress) it else BackupSave.None }
  }

  private suspend fun saveTo(destination: BackupDestination, password: String?): BackupSave {
    val sizeBefore = destination.sizeInBytes()
    return try {
      backupFiles.create(password, destination.sink)
      BackupSave.Saved(hasPassword = password != null)
    } catch (_: BackupNotSavedException) {
      destination.cleanUpAfterFailure(sizeBefore)
    }
  }
}

private suspend fun BackupDestination.cleanUpAfterFailure(sizeBefore: Long?): BackupSave.NotSaved {
  val isUnfinishedBackup = hasBegunWriting || sizeBefore == 0L
  return BackupSave.NotSaved(
    replacedFileIsGone = hasBegunWriting && sizeBefore != null && sizeBefore > 0,
    fileLeft = when {
      isUnfinishedBackup -> if (delete()) null else FileLeft.Incomplete
      sizeBefore == null -> FileLeft.MaybeOlder
      else -> null
    },
  )
}
