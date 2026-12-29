package dev.marzahn.tabs.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.backup.BackupSaveSnackbarEffect
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.backup.RestoreFileEffect
import dev.marzahn.tabs.ui.common.ActionRow
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.common.SwitchRow
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.resources.ic_settings_backup_restore
import dev.marzahn.tabs.ui.resources.ic_settings_save
import dev.marzahn.tabs.ui.resources.settings_backup_section
import dev.marzahn.tabs.ui.resources.settings_error
import dev.marzahn.tabs.ui.resources.settings_names
import dev.marzahn.tabs.ui.resources.settings_names_off_body
import dev.marzahn.tabs.ui.resources.settings_names_on_body
import dev.marzahn.tabs.ui.resources.settings_nothing_to_save
import dev.marzahn.tabs.ui.resources.settings_privacy_section
import dev.marzahn.tabs.ui.resources.settings_restore_backup
import dev.marzahn.tabs.ui.resources.settings_restore_backup_body
import dev.marzahn.tabs.ui.resources.settings_restore_backup_body_empty
import dev.marzahn.tabs.ui.resources.settings_save_backup
import dev.marzahn.tabs.ui.resources.settings_save_backup_body
import dev.marzahn.tabs.ui.resources.settings_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
  viewModel: SettingsViewModel,
  backupSaver: BackupSaver,
  restoreFileChooser: RestoreFileChooser,
  onBack: () -> Unit,
  onSaveBackup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val namesAreShown by viewModel.namesAreShown.collectAsStateWithLifecycle()
  val appLockSetting by viewModel.appLockSetting.collectAsStateWithLifecycle()
  val untoldFailure by viewModel.untoldFailure.collectAsStateWithLifecycle()
  val backupSection by viewModel.backupSection.collectAsStateWithLifecycle()
  val backupSave by backupSaver.save.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  BackupSaveSnackbarEffect(backupSave, snackbarHostState, onAcknowledge = backupSaver::acknowledgeResult)
  RestoreFileEffect(restoreFileChooser, snackbarHostState)
  untoldFailure?.let { failure ->
    key(failure) {
      PassingSnackbarEffect(
        message = stringResource(failure.message),
        snackbarHostState = snackbarHostState,
        onAcknowledge = { viewModel.acknowledge(failure) },
      )
    }
  }

  PinnedBarScaffold(
    modifier = modifier,
    snackbarHostState = snackbarHostState,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = { ScreenTopBar(Res.string.settings_title, onBack, it) },
  ) { innerPadding ->
    FormScrollColumn(innerPadding) {
      SettingsGroup(Res.string.settings_privacy_section) {
        SegmentedRows {
          NamesInRemindersRow(
            areShown = namesAreShown,
            shape = segmentedItemShape(index = 0, count = 2),
            onChange = viewModel::showNames,
          )
          AppLockRow(
            setting = appLockSetting,
            shape = segmentedItemShape(index = 1, count = 2),
            onTurnOn = viewModel::turnAppLockOn,
            onTurnOff = viewModel::turnAppLockOff,
          )
        }
      }
      BackupSection(backupSection, onSaveBackup, onRestoreBackup = viewModel::chooseFileToRestore)
    }
  }
}

@Composable
private fun NamesInRemindersRow(areShown: Boolean, shape: Shape, onChange: (Boolean) -> Unit) {
  SwitchRow(
    label = stringResource(Res.string.settings_names),
    subtitle = stringResource(
      if (areShown) Res.string.settings_names_on_body else Res.string.settings_names_off_body,
    ),
    icon = Res.drawable.ic_notifications_active,
    checked = areShown,
    shape = shape,
    onCheckedChange = onChange,
  )
}

@Composable
private fun BackupSection(state: BackupSectionState, onSaveBackup: () -> Unit, onRestoreBackup: () -> Unit) {
  when (state) {
    BackupSectionState.Loading -> Unit
    is BackupSectionState.Error -> SettingsGroup(Res.string.settings_backup_section) {
      Text(stringResource(Res.string.settings_error))
    }
    is BackupSectionState.Content -> SettingsGroup(Res.string.settings_backup_section) {
      SegmentedRows {
        SaveBackupRow(enabled = state.hasMedications, onClick = onSaveBackup)
        RestoreBackupRow(
          subtitle = if (state.hasMedications) {
            Res.string.settings_restore_backup_body
          } else {
            Res.string.settings_restore_backup_body_empty
          },
          onClick = onRestoreBackup,
        )
      }
      AndroidBackupCard(modifier = Modifier.padding(top = TabsTheme.spacing.extraSmall))
    }
  }
}

@Composable
private fun SettingsGroup(title: StringResource, content: @Composable ColumnScope.() -> Unit) {
  FormSection(title = stringResource(title), spacing = TabsTheme.spacing.small, content = content)
}

@Composable
private fun SegmentedRows(rows: @Composable ColumnScope.() -> Unit) =
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline), content = rows)

@Composable
private fun SaveBackupRow(enabled: Boolean, onClick: () -> Unit) {
  ActionRow(
    label = stringResource(Res.string.settings_save_backup),
    subtitle = stringResource(
      if (enabled) Res.string.settings_save_backup_body else Res.string.settings_nothing_to_save,
    ),
    icon = Res.drawable.ic_settings_save,
    enabled = enabled,
    onClick = onClick,
    shape = segmentedItemShape(index = 0, count = 2),
  )
}

@Composable
private fun RestoreBackupRow(subtitle: StringResource, onClick: () -> Unit) {
  ActionRow(
    icon = Res.drawable.ic_settings_backup_restore,
    label = stringResource(Res.string.settings_restore_backup),
    subtitle = stringResource(subtitle),
    enabled = true,
    onClick = onClick,
    shape = segmentedItemShape(index = 1, count = 2),
  )
}
