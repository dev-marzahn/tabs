package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.ConfirmDialog
import dev.marzahn.tabs.ui.common.ConnectedToggleGroup
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.common.FormCardWithInfo
import dev.marzahn.tabs.ui.common.FormGroup
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.asOnlyLayer
import dev.marzahn.tabs.ui.common.fieldSupport
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_choose_place
import dev.marzahn.tabs.ui.resources.backup_no_password
import dev.marzahn.tabs.ui.resources.backup_no_password_info
import dev.marzahn.tabs.ui.resources.backup_not_saved_choose_another
import dev.marzahn.tabs.ui.resources.backup_not_saved_title
import dev.marzahn.tabs.ui.resources.backup_password_help
import dev.marzahn.tabs.ui.resources.backup_password_info
import dev.marzahn.tabs.ui.resources.backup_password_too_short
import dev.marzahn.tabs.ui.resources.backup_repeated_password_different
import dev.marzahn.tabs.ui.resources.backup_repeated_password_missing
import dev.marzahn.tabs.ui.resources.backup_save_intro
import dev.marzahn.tabs.ui.resources.backup_save_title
import dev.marzahn.tabs.ui.resources.backup_saving
import dev.marzahn.tabs.ui.resources.backup_with_password
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val PasswordChoice.label: StringResource
  get() = when (this) {
    PasswordChoice.WithPassword -> Res.string.backup_with_password
    PasswordChoice.NoPassword -> Res.string.backup_no_password
  }

private class SaveBackupActions(
  val onSelectChoice: (PasswordChoice) -> Unit,
  val onChangePassword: (String) -> Unit,
  val onChangeRepeatedPassword: (String) -> Unit,
  val onChooseWhereToSave: () -> Unit,
)

private fun SaveBackupViewModel.actions() = SaveBackupActions(
  onSelectChoice = ::selectChoice,
  onChangePassword = ::changePassword,
  onChangeRepeatedPassword = ::changeRepeatedPassword,
  onChooseWhereToSave = ::chooseWhereToSave,
)

@Composable
internal fun SaveBackupScreen(viewModel: SaveBackupViewModel, modifier: Modifier = Modifier) {
  val form by viewModel.form.collectAsStateWithLifecycle()
  val save by viewModel.save.collectAsStateWithLifecycle()
  val saveBeforeStop by viewModel.saveBeforeStop.collectAsStateWithLifecycle()
  val isLocked = save is BackupSave.InProgress || save is BackupSave.Saved
  val actions = remember(viewModel) { viewModel.actions() }
  val snackbarHostState = remember { SnackbarHostState() }

  SideEffect(Unit) { viewModel.removeRestoreEndedByStop() }
  SaveEffect(save, onSucceed = viewModel::close)
  saveBeforeStop?.let {
    BackupSaveSnackbarEffect(it, snackbarHostState.asOnlyLayer(), onAcknowledge = viewModel::acknowledgeResult)
  }
  PickerMissingEffect(form.isPickerMissing, snackbarHostState, onAcknowledge = viewModel::pickerMissingShown)

  BackupScaffold(
    title = Res.string.backup_save_title,
    isLocked = isLocked,
    snackbarHostState = snackbarHostState,
    onClose = viewModel::close,
    modifier = modifier,
    bottomBar = {
      BottomActionBar(
        label = stringResource(if (isLocked) Res.string.backup_saving else Res.string.backup_choose_place),
        enabled = !isLocked && !save.isBusy,
        isWorking = isLocked,
        onPress = actions.onChooseWhereToSave,
      )
    },
  ) { innerPadding ->
    FormScrollColumn(innerPadding) {
      SaveBackupFields(form = form, enabled = !isLocked, actions = actions)
    }
  }

  val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  val failure = save as? BackupSave.NotSaved
  if (failure != null && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
    ConfirmDialog(
      title = stringResource(Res.string.backup_not_saved_title),
      body = failedSaveExplanation(failure.remains),
      confirm = stringResource(Res.string.backup_not_saved_choose_another),
      onCancel = viewModel::acknowledgeResult,
      onConfirm = viewModel::chooseAnotherPlace,
    )
  }
}

@Composable
private fun SaveEffect(save: BackupSave.SinceStart, onSucceed: () -> Unit) {
  val screenReader = rememberScreenReader()
  val savingText = stringResource(Res.string.backup_saving)
  SideEffect(save) {
    when (save) {
      BackupSave.None,
      BackupSave.CleaningUpAfterStop,
      is BackupSave.NotSaved,
      -> Unit
      is BackupSave.InProgress -> screenReader.announce(savingText)
      is BackupSave.Saved -> onSucceed()
    }
  }
}

@Composable
private fun SaveBackupFields(form: SaveBackupForm, enabled: Boolean, actions: SaveBackupActions) {
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.extraLarge)) {
    Text(text = stringResource(Res.string.backup_save_intro), style = MaterialTheme.typography.bodyLarge)
    FormGroup {
      ConnectedToggleGroup(
        options = PasswordChoice.entries,
        selected = form.choice,
        label = { stringResource(it.label) },
        onSelect = actions.onSelectChoice,
        enabled = enabled,
      )
      FormPart(shown = form.choice) { choice ->
        when (choice) {
          PasswordChoice.WithPassword -> PasswordFields(form = form, enabled = enabled, actions = actions)
          PasswordChoice.NoPassword -> FormInfoCard(
            heading = null,
            text = stringResource(Res.string.backup_no_password_info),
          )
        }
      }
    }
  }
}

@Composable
private fun PasswordFields(form: SaveBackupForm, enabled: Boolean, actions: SaveBackupActions) {
  val passwordFocus = remember { FieldFocus() }
  val repeatedPasswordFocus = remember { FieldFocus() }
  val passwordError = if (form.isPasswordTooShort) stringResource(Res.string.backup_password_too_short) else null
  val repeatedPasswordError = when (form.repeatedPasswordError) {
    RepeatedPasswordError.Missing -> stringResource(Res.string.backup_repeated_password_missing)
    RepeatedPasswordError.Different -> stringResource(Res.string.backup_repeated_password_different)
    null -> null
  }
  FieldErrorsEffect(
    refusals = form.refusals,
    errorsInFieldOrder = listOfNotNull(
      passwordError?.let { FieldError(passwordFocus, it) },
      repeatedPasswordError?.let { FieldError(repeatedPasswordFocus, it) },
    ),
  )

  FormCardWithInfo(stringResource(Res.string.backup_password_info)) {
    PasswordField(
      initialPassword = form.password,
      onPasswordChange = actions.onChangePassword,
      labels = PasswordFieldLabels.Password,
      enabled = enabled,
      imeAction = ImeAction.Next,
      onImeAction = repeatedPasswordFocus::takeCursor,
      support = fieldSupport(passwordError, help = stringResource(Res.string.backup_password_help)),
      modifier = passwordFocus.modifier,
    )
    PasswordField(
      initialPassword = form.repeatedPassword,
      onPasswordChange = actions.onChangeRepeatedPassword,
      labels = PasswordFieldLabels.RepeatedPassword,
      enabled = enabled,
      imeAction = ImeAction.Done,
      onImeAction = actions.onChooseWhereToSave,
      support = fieldSupport(repeatedPasswordError),
      modifier = repeatedPasswordFocus.modifier,
    )
  }
}
