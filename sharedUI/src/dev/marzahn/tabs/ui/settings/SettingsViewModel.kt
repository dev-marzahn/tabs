package dev.marzahn.tabs.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.ChangeEnding
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.settings_lock_still_off
import dev.marzahn.tabs.ui.resources.settings_lock_still_off_locked_out
import dev.marzahn.tabs.ui.resources.settings_lock_still_on
import dev.marzahn.tabs.ui.resources.settings_lock_still_on_locked_out
import dev.marzahn.tabs.ui.resources.settings_not_saved
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

sealed interface BackupSectionState {
  data object Loading : BackupSectionState

  data class Error(val cause: Throwable) : BackupSectionState

  data class Content(val hasMedications: Boolean) : BackupSectionState
}

internal class ChangeFailure(val message: StringResource)

internal class SettingsViewModel(
  medicationRepository: MedicationRepository,
  private val reminderNames: ReminderNames,
  private val appLock: AppLock,
  private val restoreFileChooser: RestoreFileChooser,
) : ViewModel() {
  val namesAreShown: StateFlow<Boolean> = reminderNames.areShown

  val appLockSetting: StateFlow<AppLockSetting> =
    combine(appLock.isOn, appLock.unlockMeans, appLock.isBiometricPossible, ::AppLockSetting)
      .stateIn(viewModelScope, SharingStarted.Eagerly, currentAppLockSetting())

  private val _untoldFailure = MutableStateFlow<ChangeFailure?>(null)
  val untoldFailure: StateFlow<ChangeFailure?> = _untoldFailure.asStateFlow()

  val backupSection: StateFlow<BackupSectionState> = medicationRepository.observeAll()
    .map<_, BackupSectionState> { BackupSectionState.Content(hasMedications = it.isNotEmpty()) }
    .catch { emit(BackupSectionState.Error(it)) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, BackupSectionState.Loading)

  private var appLockChange: Job? = null

  fun showNames(shown: Boolean) {
    viewModelScope.launch {
      val wasSaved = reminderNames.setShown(shown)
      _untoldFailure.value = if (wasSaved) null else ChangeFailure(Res.string.settings_not_saved)
    }
  }

  fun turnAppLockOn(words: TurnOnWords) = changeAppLock(
    notConfirmed = Res.string.settings_lock_still_off,
    lockedOut = Res.string.settings_lock_still_off_locked_out,
  ) { appLock.turnOn(words) }

  fun turnAppLockOff(promptTitle: String) = changeAppLock(
    notConfirmed = Res.string.settings_lock_still_on,
    lockedOut = Res.string.settings_lock_still_on_locked_out,
  ) { appLock.turnOff(promptTitle) }

  fun acknowledge(failure: ChangeFailure) {
    _untoldFailure.compareAndSet(expect = failure, update = null)
  }

  fun chooseFileToRestore() {
    viewModelScope.launch { restoreFileChooser.choose() }
  }

  private fun changeAppLock(
    notConfirmed: StringResource,
    lockedOut: StringResource,
    change: suspend () -> ChangeEnding,
  ) {
    if (appLockChange?.isActive == true) return
    appLockChange = viewModelScope.launch {
      val message = when (change()) {
        PromptAnswer.Confirmed, PromptAnswer.Cancelled -> null
        PromptAnswer.NotRecognised -> notConfirmed
        PromptAnswer.LockedOut -> lockedOut
        PromptAnswer.BiometricGone -> notConfirmed.takeIf { currentAppLockSetting().canBeChanged }
        ChangeEnding.NotKept -> Res.string.settings_not_saved
      }
      _untoldFailure.value = message?.let(::ChangeFailure)
    }
  }

  private fun currentAppLockSetting() =
    AppLockSetting(appLock.isOn.value, appLock.unlockMeans.value, appLock.isBiometricPossible.value)
}
