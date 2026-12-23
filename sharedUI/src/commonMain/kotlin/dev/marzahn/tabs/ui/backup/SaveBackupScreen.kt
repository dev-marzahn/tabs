package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.addmedication.ConnectedToggleGroup
import dev.marzahn.tabs.ui.addmedication.FormInfoCard
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.common.PassingSnackbarEffect
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_choose_place
import dev.marzahn.tabs.ui.resources.backup_close
import dev.marzahn.tabs.ui.resources.backup_no_file_picker
import dev.marzahn.tabs.ui.resources.backup_no_password
import dev.marzahn.tabs.ui.resources.backup_no_password_info
import dev.marzahn.tabs.ui.resources.backup_not_saved_cancel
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveBackupScreen(viewModel: SaveBackupViewModel, modifier: Modifier = Modifier) {
  val form by viewModel.form.collectAsStateWithLifecycle()
  val save by viewModel.save.collectAsStateWithLifecycle()
  val saveBeforeStop by viewModel.saveBeforeStop.collectAsStateWithLifecycle()
  val isLocked = save is BackupSave.InProgress || save is BackupSave.Saved
  val actions = remember(viewModel) { viewModel.actions() }
  val snackbarHostState = remember { SnackbarHostState() }

  SaveEffect(save, onSucceed = viewModel::close)
  saveBeforeStop?.let {
    BackupSaveSnackbarEffect(it, snackbarHostState, onAcknowledge = viewModel::acknowledgeResult)
  }
  if (form.isPickerMissing) {
    PassingSnackbarEffect(
      message = stringResource(Res.string.backup_no_file_picker),
      snackbarHostState = snackbarHostState,
      onAcknowledge = viewModel::pickerMissingShown,
    )
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = isLocked,
    onBackCompleted = {},
  )

  PinnedBarScaffold(
    modifier = modifier,
    snackbarHostState = snackbarHostState,
    topBar = {
      FormTopBar(
        title = stringResource(Res.string.backup_save_title),
        scrollBehavior = it,
        navigationContentDescription = stringResource(Res.string.backup_close),
        navigationEnabled = !isLocked,
        onNavigate = viewModel::close,
      )
    },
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
    NotSavedDialog(failure, onCancel = viewModel::acknowledgeResult, onChooseAnother = viewModel::chooseAnotherPlace)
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
    ConnectedToggleGroup(
      options = PasswordChoice.entries,
      selected = form.choice,
      label = { stringResource(it.label) },
      onSelect = actions.onSelectChoice,
      enabled = enabled,
    )
    when (form.choice) {
      PasswordChoice.WithPassword -> {
        PasswordFields(form = form, enabled = enabled, actions = actions)
        FormInfoCard(heading = null, text = stringResource(Res.string.backup_password_info))
      }
      PasswordChoice.NoPassword -> FormInfoCard(
        heading = null,
        text = stringResource(Res.string.backup_no_password_info),
      )
    }
  }
}

@Composable
private fun PasswordFields(form: SaveBackupForm, enabled: Boolean, actions: SaveBackupActions) {
  val passwordFocus = remember { FocusRequester() }
  val repeatedPasswordFocus = remember { FocusRequester() }
  val screenReader = rememberScreenReader()
  val passwordError = if (form.isPasswordTooShort) stringResource(Res.string.backup_password_too_short) else null
  val repeatedPasswordError = when (form.repeatedPasswordError) {
    RepeatedPasswordError.Missing -> stringResource(Res.string.backup_repeated_password_missing)
    RepeatedPasswordError.Different -> stringResource(Res.string.backup_repeated_password_different)
    null -> null
  }
  SideEffect(form.refusals) {
    if (form.isRefused) {
      (if (form.isPasswordTooShort) passwordFocus else repeatedPasswordFocus).requestFocus()
      screenReader.announce(listOfNotNull(passwordError, repeatedPasswordError).joinToString(" "))
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.extraLarge)) {
    PasswordField(
      password = form.password,
      onPasswordChange = actions.onChangePassword,
      labels = PasswordFieldLabels.Password,
      enabled = enabled,
      imeAction = ImeAction.Next,
      onImeAction = { repeatedPasswordFocus.requestFocus() },
      helpText = stringResource(Res.string.backup_password_help),
      errorText = passwordError,
      modifier = Modifier.focusRequester(passwordFocus),
    )
    PasswordField(
      password = form.repeatedPassword,
      onPasswordChange = actions.onChangeRepeatedPassword,
      labels = PasswordFieldLabels.RepeatedPassword,
      enabled = enabled,
      imeAction = ImeAction.Done,
      onImeAction = actions.onChooseWhereToSave,
      errorText = repeatedPasswordError,
      modifier = Modifier.focusRequester(repeatedPasswordFocus),
    )
  }
}

@Composable
private fun NotSavedDialog(failure: BackupSave.NotSaved, onCancel: () -> Unit, onChooseAnother: () -> Unit) {
  AlertDialog(
    onDismissRequest = onCancel,
    title = { Text(stringResource(Res.string.backup_not_saved_title)) },
    text = { Text(failedSaveExplanation(failure.remains)) },
    confirmButton = {
      TextButton(onClick = onChooseAnother) { Text(stringResource(Res.string.backup_not_saved_choose_another)) }
    },
    dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(Res.string.backup_not_saved_cancel)) } },
  )
}
