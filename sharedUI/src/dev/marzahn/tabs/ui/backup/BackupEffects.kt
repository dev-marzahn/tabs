package dev.marzahn.tabs.ui.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.common.asOnlyLayer

@Composable
internal fun BackupEffects(
  saver: BackupSaver,
  fileChooser: RestoreFileChooser,
  snackbarHostState: SnackbarHostState,
) {
  val save by saver.save.collectAsStateWithLifecycle()
  BackupSaveSnackbarEffect(save, snackbarHostState.asOnlyLayer(), onAcknowledge = saver::acknowledgeResult)
  RestoreFileEffect(fileChooser, snackbarHostState)
}
