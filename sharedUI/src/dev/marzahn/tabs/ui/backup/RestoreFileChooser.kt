package dev.marzahn.tabs.ui.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch

class RestoreFileChooser(private val filePicker: BackupFilePicker, private val navigator: TabsNavigator) {
  private var isChoosing = false
  private val _pickedFile = MutableStateFlow<BackupSource?>(null)
  val pickedFile: StateFlow<BackupSource?> = _pickedFile.asStateFlow()
  private val _isPickerMissing = MutableStateFlow(false)
  val isPickerMissing: StateFlow<Boolean> = _isPickerMissing.asStateFlow()

  fun chooseIn(scope: CoroutineScope) {
    scope.launch { choose() }
  }

  suspend fun choose() {
    if (isChoosing) return
    isChoosing = true
    try {
      when (val choice = filePicker.chooseFileToOpen()) {
        is FileChoice.Chosen -> _pickedFile.value = choice.file
        FileChoice.Closed -> Unit
        FileChoice.NoPicker -> _isPickerMissing.value = true
      }
    } finally {
      isChoosing = false
    }
  }

  fun openPickedFile() = navigator.popToOrOpen(RestoreBackup)

  fun takePickedFile(): BackupSource? = _pickedFile.getAndUpdate { null }

  fun pickerMissingShown() {
    _isPickerMissing.value = false
  }
}

@Composable
internal fun RestoreFileEffect(chooser: RestoreFileChooser, snackbarHostState: SnackbarHostState) {
  val pickedFile by chooser.pickedFile.collectAsStateWithLifecycle()
  val isPickerMissing by chooser.isPickerMissing.collectAsStateWithLifecycle()
  SideEffect(pickedFile) {
    if (pickedFile != null) chooser.openPickedFile()
  }
  PickerMissingEffect(isPickerMissing, snackbarHostState, onAcknowledge = chooser::pickerMissingShown)
}
