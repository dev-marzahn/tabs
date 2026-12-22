package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.ui.navigation.SaveBackup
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

class SaveBackupViewModel(
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val filePicker: BackupFilePicker,
  private val saver: BackupSaver,
  private val navigator: TabsNavigator,
) : ViewModel() {
  private val earlierResult = saver.save.value.takeUnless { it is BackupSave.InProgress }
  val save: StateFlow<BackupSave> = saver.save
    .map(::withoutEarlierResult)
    .stateIn(viewModelScope, SharingStarted.Eagerly, withoutEarlierResult(saver.save.value))
  private val _form = MutableStateFlow((save.value as? BackupSave.InProgress)?.form ?: SaveBackupForm())
  val form: StateFlow<SaveBackupForm> = _form.asStateFlow()
  private var picking: Job? = null
  private val isInFront: Boolean
    get() = navigator.currentRoute == SaveBackup

  fun selectChoice(choice: PasswordChoice) = _form.update { it.copy(choice = choice) }

  fun changePassword(text: String) = _form.update { it.copy(password = text, isPasswordTooShort = false) }

  fun changeRepeatedPassword(text: String) =
    _form.update { it.copy(repeatedPassword = text, repeatedPasswordError = null) }

  fun chooseWhereToSave() {
    if (picking?.isActive == true || saver.save.value is BackupSave.InProgress) return
    val form = _form.value.copy(failure = null).checked()
    _form.value = form
    if (!form.isRefused) {
      picking = viewModelScope.launch { pickAndSave(form) }
    }
  }

  fun close() {
    if (isInFront) navigator.pop()
  }

  fun showFailure(failure: BackupSave.NotSaved) {
    if (!isInFront) return
    _form.update { it.copy(failure = failure) }
    saver.acknowledgeResult()
  }

  fun dismissFailure() = _form.update { it.copy(failure = null) }

  fun pickerMissingShown() = _form.update { it.copy(isPickerMissing = false) }

  private fun withoutEarlierResult(save: BackupSave): BackupSave =
    if (save === earlierResult) BackupSave.None else save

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
