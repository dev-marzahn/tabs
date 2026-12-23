package dev.marzahn.tabs.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BackupSectionState {
  data object Loading : BackupSectionState

  data class Error(val cause: Throwable) : BackupSectionState

  data class Content(val hasMedications: Boolean) : BackupSectionState
}

class SaveFailure

class SettingsViewModel(
  medicationRepository: MedicationRepository,
  private val reminderNames: ReminderNames,
  private val restoreFileChooser: RestoreFileChooser,
) : ViewModel() {
  val namesAreShown: StateFlow<Boolean> = reminderNames.areShown

  private val _untoldSaveFailure = MutableStateFlow<SaveFailure?>(null)
  val untoldSaveFailure: StateFlow<SaveFailure?> = _untoldSaveFailure.asStateFlow()

  val backupSection: StateFlow<BackupSectionState> = medicationRepository.observeAll()
    .map<_, BackupSectionState> { BackupSectionState.Content(hasMedications = it.isNotEmpty()) }
    .catch { emit(BackupSectionState.Error(it)) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, BackupSectionState.Loading)

  fun showNames(shown: Boolean) {
    viewModelScope.launch {
      val wasSaved = reminderNames.setShown(shown)
      _untoldSaveFailure.value = if (wasSaved) null else SaveFailure()
    }
  }

  fun acknowledge(failure: SaveFailure) {
    _untoldSaveFailure.compareAndSet(expect = failure, update = null)
  }

  fun chooseFileToRestore() {
    viewModelScope.launch { restoreFileChooser.choose() }
  }
}
