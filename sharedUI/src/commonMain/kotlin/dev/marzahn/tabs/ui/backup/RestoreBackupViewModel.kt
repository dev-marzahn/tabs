package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.BackupRefusal
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.toLocalDateTime

private const val IS_REPLACING = "isReplacing"

class RestoreBackupViewModel(
  private val fileChooser: RestoreFileChooser,
  private val backupFiles: BackupFiles,
  private val medicationRepository: MedicationRepository,
  private val timeZoneProvider: TimeZoneProvider,
  private val notices: RestoredBackupNotices,
  private val savedState: SavedStateHandle,
) : ViewModel() {
  private val _progress = MutableStateFlow(
    when {
      fileChooser.pickedFile.value != null -> RestoreProgress.Underway(RestoreStep.Opening)
      savedState.get<Boolean>(IS_REPLACING) == true -> RestoreProgress.Ended(step = null, RestoreExit.Today)
      else -> RestoreProgress.Ended(step = null, RestoreExit.Back)
    },
  )
  val progress: StateFlow<RestoreProgress> = _progress.asStateFlow()
  private val stepUnderway get() = (_progress.value as? RestoreProgress.Underway)?.step
  private var opening: Job? = null

  init {
    viewModelScope.launch {
      fileChooser.pickedFile.filterNotNull().collect { fileChooser.takePickedFile()?.let(::openFromStart) }
    }
  }

  fun changePassword(text: String) {
    val entering = stepUnderway as? RestoreStep.EnteringPassword ?: return
    _progress.value = RestoreProgress.Underway(entering.copy(password = text, error = null))
  }

  fun openWithPassword() {
    val entering = stepUnderway as? RestoreStep.EnteringPassword ?: return
    when {
      entering.isChecking -> Unit
      entering.password.isEmpty() ->
        _progress.value = RestoreProgress.Underway(entering.refused(RestorePasswordError.Missing))
      else -> {
        val checking = entering.copy(isChecking = true)
        _progress.value = RestoreProgress.Underway(checking)
        open(checking)
      }
    }
  }

  fun chooseAnotherFile() {
    if (stepUnderway is RestoreStep.FileRefused) viewModelScope.launch { fileChooser.choose() }
  }

  fun openAgain() {
    val refused = stepUnderway as? RestoreStep.FileRefused ?: return
    openFromStart(refused.file)
  }

  fun restore() {
    val backup = (stepUnderway as? RestoreStep.HoldingBackup)?.backup ?: return
    savedState[IS_REPLACING] = true
    _progress.value = RestoreProgress.Underway(RestoreStep.Restoring)
    viewModelScope.launch {
      withContext(NonCancellable) { finish(backup, backupFiles.restore(backup)) }
    }
  }

  fun close() {
    val step = stepUnderway?.takeIf { it != RestoreStep.Restoring } ?: return
    opening?.cancel()
    step.closeHeldBackup()
    if (step is RestoreStep.NothingRestored) notices.failureWasSaid()
    _progress.value = RestoreProgress.Ended(step, RestoreExit.Back)
  }

  override fun onCleared() {
    stepUnderway?.closeHeldBackup()
  }

  private fun openFromStart(file: BackupSource) {
    stepUnderway?.closeHeldBackup()
    _progress.value = RestoreProgress.Underway(RestoreStep.Opening)
    open(RestoreStep.EnteringPassword(file))
  }

  private fun open(entering: RestoreStep.EnteringPassword) {
    opening?.cancel()
    opening = viewModelScope.launch { _progress.value = RestoreProgress.Underway(stepAfterOpening(entering)) }
  }

  private suspend fun stepAfterOpening(entering: RestoreStep.EnteringPassword): RestoreStep {
    val file = entering.file
    val medicationsInTabs = runCatchingNonCancellation { medicationRepository.observeAll().first().size }
      .getOrElse { return RestoreStep.MedicationsUnreadable }
    return when (val result = backupFiles.open(file, entering.password.ifEmpty { null })) {
      is BackupOpenResult.Opened -> RestoreStep.Confirming(
        backup = result.backup,
        savedAt = result.backup.savedAt.toLocalDateTime(timeZoneProvider.current()),
        medicationsInTabs = medicationsInTabs,
      )
      is BackupOpenResult.Refused -> when (result.reason) {
        BackupRefusal.NeedsPassword -> entering
        BackupRefusal.WrongPassword -> entering.refused(RestorePasswordError.Wrong)
        BackupRefusal.CouldNotBeOpened -> RestoreStep.FileRefused(file, FileProblem.CouldNotBeOpened)
        BackupRefusal.Damaged -> RestoreStep.FileRefused(file, FileProblem.Damaged)
        BackupRefusal.NotATabsBackup -> RestoreStep.FileRefused(file, FileProblem.NotATabsBackup)
        BackupRefusal.FromNewerTabs -> RestoreStep.FileRefused(file, FileProblem.FromNewerTabs)
      }
    }
  }

  private fun finish(backup: OpenedBackup, result: RestoreResult) {
    when (result) {
      RestoreResult.Restored, RestoreResult.RestoredWithoutReminders -> {
        notices.post(backup.medicationCount, remindersAreSet = result == RestoreResult.Restored)
        _progress.value = RestoreProgress.Ended(RestoreStep.Restoring, RestoreExit.Today)
      }
      RestoreResult.NothingRestored -> if (viewModelScope.isActive) {
        savedState[IS_REPLACING] = false
        _progress.value = RestoreProgress.Underway(RestoreStep.NothingRestored(backup))
      } else {
        backup.close()
      }
    }
  }
}

private fun RestoreStep.closeHeldBackup() {
  (this as? RestoreStep.HoldingBackup)?.backup?.close()
}
