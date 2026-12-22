package dev.marzahn.tabs.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.backup.BackupSaveSnackbarEffect
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.MedicationRowCard
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_settings_save
import dev.marzahn.tabs.ui.resources.settings_backup_section
import dev.marzahn.tabs.ui.resources.settings_error
import dev.marzahn.tabs.ui.resources.settings_nothing_to_save
import dev.marzahn.tabs.ui.resources.settings_save_backup
import dev.marzahn.tabs.ui.resources.settings_save_backup_body
import dev.marzahn.tabs.ui.resources.settings_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
  viewModel: SettingsViewModel,
  backupSaver: BackupSaver,
  onBack: () -> Unit,
  onSaveBackup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val backupSave by backupSaver.save.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  BackupSaveSnackbarEffect(backupSave, snackbarHostState, onAcknowledge = backupSaver::acknowledgeResult)

  PinnedBarScaffold(
    modifier = modifier,
    snackbarHostState = snackbarHostState,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = { ScreenTopBar(Res.string.settings_title, onBack, it) },
  ) { innerPadding ->
    when (val state = uiState) {
      SettingsUiState.Loading -> Unit
      is SettingsUiState.Error -> FormScrollColumn(innerPadding) { Text(stringResource(Res.string.settings_error)) }
      is SettingsUiState.Content -> FormScrollColumn(innerPadding) {
        FormSection(
          title = stringResource(Res.string.settings_backup_section),
          spacing = TabsTheme.spacing.small,
        ) {
          SaveBackupRow(enabled = state.hasMedications, onClick = onSaveBackup)
        }
      }
    }
  }
}

@Composable
private fun SaveBackupRow(enabled: Boolean, onClick: () -> Unit) {
  val shape = segmentedItemShape(index = 0, count = 1)
  val colors = MaterialTheme.colorScheme
  val disabledColor = colors.onSurface.copy(alpha = DISABLED_ALPHA)
  MedicationRowCard(
    label = stringResource(Res.string.settings_save_backup),
    labelColor = if (enabled) colors.onSurface else disabledColor,
    subtitle = stringResource(
      if (enabled) Res.string.settings_save_backup_body else Res.string.settings_nothing_to_save,
    ),
    subtitleMaxLines = Int.MAX_VALUE,
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = if (enabled) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (enabled) colors.onPrimaryContainer else disabledColor,
        icon = Res.drawable.ic_settings_save,
      )
    },
    modifier = Modifier
      .clip(shape)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
  )
}
