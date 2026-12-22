package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupNotSavedException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupSaver(
  private val backupFiles: BackupFiles,
  private val records: BackupSaveRecords,
  private val destinations: BackupDestinations,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  private val scopeOutlivingTheForm = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _save = MutableStateFlow<BackupSave>(BackupSave.None)
  val save: StateFlow<BackupSave> = _save.asStateFlow()

  fun start(form: SaveBackupForm, destination: BackupDestination) {
    _save.value = BackupSave.InProgress(form)
    scopeOutlivingTheForm.launch {
      _save.value = withContext(dispatcher) {
        saveTo(destination, form.passwordToUse).also { recordEnd(destination, it) }
      }
    }
  }

  fun acknowledgeResult() {
    if (_save.value.isBusy) return
    records.clear()
    _save.value = BackupSave.None
  }

  fun recoverAfterStop() {
    if (_save.value != BackupSave.None) return
    when (val record = records.read()) {
      null -> {
        records.clear()
        destinations.releaseAllAccess()
      }
      is BackupSave.Result -> {
        destinations.releaseAllAccess()
        _save.value = BackupSave.FromBeforeStop(record)
      }
      is UnfinishedSave -> cleanUpAfterStop(destinations.at(record.place), record)
    }
  }

  fun placeChosenAfterStop(destination: BackupDestination) {
    scopeOutlivingTheForm.launch {
      _save.first { it is BackupSave.None || it is BackupSave.FromBeforeStop }
      cleanUpAfterStop(destination, UnfinishedSave(destination.place))
    }
  }

  private fun cleanUpAfterStop(destination: BackupDestination, unfinished: UnfinishedSave) {
    _save.value = BackupSave.CleaningUpAfterStop
    scopeOutlivingTheForm.launch {
      val cutOff = withContext(dispatcher) {
        records.write(unfinished)
        destination.keepAccess()
        BackupSave.CutOff(destination.cleanUp(unfinished)).also { recordEnd(destination, it) }
      }
      _save.value = BackupSave.FromBeforeStop(cutOff)
    }
  }

  private suspend fun saveTo(destination: BackupDestination, password: String?): BackupSave.Ended {
    var unfinished = UnfinishedSave(destination.place)
    fun recordProgress(progress: UnfinishedSave) {
      unfinished = progress
      if (!records.write(progress)) throw BackupNotSavedException()
    }
    return try {
      recordProgress(unfinished)
      destination.keepAccess()
      recordProgress(unfinished.copy(sizeBefore = destination.sizeInBytes()))
      backupFiles.create(
        password,
        destination.sink(onOpened = { recordProgress(unfinished.copy(hasBegunWriting = true)) }),
      )
      BackupSave.Saved(hasPassword = password != null)
    } catch (_: BackupNotSavedException) {
      BackupSave.NotSaved(destination.cleanUp(unfinished))
    }
  }

  private suspend fun recordEnd(destination: BackupDestination, result: BackupSave.Result) {
    val isRecorded = records.write(result)
    if (!isRecorded) records.clear()
    destination.releaseAccess()
  }
}

private suspend fun BackupDestination.cleanUp(unfinished: UnfinishedSave): SaveRemains {
  val sizeBefore = unfinished.sizeBefore
  val size = sizeInBytes() ?: sizeBefore
  val isUnfinishedBackup = unfinished.hasBegunWriting || size == 0L
  return SaveRemains(
    replacedFileIsGone = isUnfinishedBackup && sizeBefore != null && sizeBefore > 0,
    fileLeft = when {
      isUnfinishedBackup -> if (delete()) null else FileLeft.Incomplete
      size == null -> FileLeft.MaybeOlder
      else -> null
    },
  )
}
