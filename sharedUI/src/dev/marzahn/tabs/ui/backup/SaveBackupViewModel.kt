package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.navigation.SaveBackup
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.todayIn
import kotlin.time.Clock

private const val WAS_OPEN = "wasOpen"

class SaveBackupViewModel(
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val filePicker: BackupFilePicker,
  private val saver: BackupSaver,
  private val navigator: TabsNavigator,
  savedState: SavedStateHandle,
) : ViewModel() {
  private val isBackAfterStop = savedState.get<Boolean>(WAS_OPEN) == true
  private val resultAtOpening = saver.save.value as? BackupSave.Ended
  val save: StateFlow<BackupSave.SinceStart> = shownFromSaver { save ->
    (save as? BackupSave.SinceStart)?.takeUnless { it === resultAtOpening } ?: BackupSave.None
  }
  val saveBeforeStop: StateFlow<BackupSave.FromBeforeStop?> = shownFromSaver { it as? BackupSave.FromBeforeStop }
  private val _form = MutableStateFlow((save.value as? BackupSave.InProgress)?.form ?: SaveBackupForm())
  val form: StateFlow<SaveBackupForm> = _form.asStateFlow()
  private var picking: Job? = null
  private val isInFront: Boolean
    get() = navigator.currentRoute == SaveBackup

  init {
    savedState[WAS_OPEN] = true
  }

  fun removeRestoreEndedByStop() {
    if (isBackAfterStop) navigator.leaveFor(RestoreBackup, Settings)
  }

  fun selectChoice(choice: PasswordChoice) = _form.update { it.copy(choice = choice) }

  fun changePassword(text: String) = _form.update { it.copy(password = text, isPasswordTooShort = false) }

  fun changeRepeatedPassword(text: String) =
    _form.update { it.copy(repeatedPassword = text, repeatedPasswordError = null) }

  fun chooseWhereToSave() {
    if (picking?.isActive == true || saver.save.value.isBusy) return
    val form = _form.value.checked()
    _form.value = form
    if (!form.isRefused) {
      picking = viewModelScope.launch { pickAndSave(form) }
    }
  }

  fun close() {
    if (isInFront) navigator.pop()
  }

  fun acknowledgeResult() = saver.acknowledgeResult()

  fun chooseAnotherPlace() {
    acknowledgeResult()
    chooseWhereToSave()
  }

  fun pickerMissingShown() = _form.update { it.copy(isPickerMissing = false) }

  private fun <Shown> shownFromSaver(show: (BackupSave) -> Shown): StateFlow<Shown> =
    saver.save.map(show).stateIn(viewModelScope, SharingStarted.Eagerly, show(saver.save.value))

  private suspend fun pickAndSave(form: SaveBackupForm) {
    val suggestedName = if (form.passwordToUse == null) {
      BackupFileName.Dated(clock.todayIn(timeZoneProvider.current()))
    } else {
      BackupFileName.WithPassword
    }
    when (val choice = filePicker.chooseWhereToSave(suggestedName)) {
      is FileChoice.Chosen -> saver.start(form, choice.file)
      FileChoice.Closed -> Unit
      FileChoice.NoPicker -> _form.update { it.copy(isPickerMissing = true) }
    }
  }
}
