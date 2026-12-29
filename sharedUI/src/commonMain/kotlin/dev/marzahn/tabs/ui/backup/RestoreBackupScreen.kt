package dev.marzahn.tabs.ui.backup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_close
import dev.marzahn.tabs.ui.resources.backup_restore_cancel
import dev.marzahn.tabs.ui.resources.backup_restore_choose_another
import dev.marzahn.tabs.ui.resources.backup_restore_confirm
import dev.marzahn.tabs.ui.resources.backup_restore_confirm_replace
import dev.marzahn.tabs.ui.resources.backup_restore_failed_body
import dev.marzahn.tabs.ui.resources.backup_restore_failed_title
import dev.marzahn.tabs.ui.resources.backup_restore_open
import dev.marzahn.tabs.ui.resources.backup_restore_opening
import dev.marzahn.tabs.ui.resources.backup_restore_opening_file
import dev.marzahn.tabs.ui.resources.backup_restore_restoring
import dev.marzahn.tabs.ui.resources.backup_restore_title
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.ic_backup_sync_problem
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val RestoreStep.workingText: StringResource?
  get() = when (this) {
    RestoreStep.Opening -> Res.string.backup_restore_opening_file
    is RestoreStep.EnteringPassword -> Res.string.backup_restore_opening.takeIf { isChecking }
    RestoreStep.Restoring -> Res.string.backup_restore_restoring
    is RestoreStep.FileRefused,
    RestoreStep.MedicationsUnreadable,
    is RestoreStep.HoldingBackup,
    -> null
  }

private class RestoreActions(
  val onChangePassword: (String) -> Unit,
  val onOpen: () -> Unit,
  val onOpenAgain: () -> Unit,
  val onChooseAnother: () -> Unit,
  val onRestore: () -> Unit,
  val onClose: () -> Unit,
)

private fun RestoreBackupViewModel.actions() = RestoreActions(
  onChangePassword = ::changePassword,
  onOpen = ::openWithPassword,
  onOpenAgain = ::openAgain,
  onChooseAnother = ::chooseAnotherFile,
  onRestore = ::restore,
  onClose = ::close,
)

@Composable
internal fun RestoreBackupScreen(
  viewModel: RestoreBackupViewModel,
  fileChooser: RestoreFileChooser,
  onLeave: () -> Unit,
  onShowToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val progress by viewModel.progress.collectAsStateWithLifecycle()
  val step = progress.step
  val exit = (progress as? RestoreProgress.Ended)?.exit
  val snackbarHostState = remember { SnackbarHostState() }
  val actions = remember(viewModel) { viewModel.actions() }

  RestoreFileEffect(fileChooser, snackbarHostState)
  SideEffect(exit) {
    when (exit) {
      RestoreExit.Back -> onLeave()
      RestoreExit.Today -> onShowToday()
      null -> Unit
    }
  }
  AnnounceEffect(step?.workingText)

  BackupScaffold(
    title = Res.string.backup_restore_title,
    isLocked = step == RestoreStep.Restoring,
    snackbarHostState = snackbarHostState,
    onClose = actions.onClose,
    modifier = modifier,
    bottomBar = { StepCrossfade(step) { RestoreStepBar(it, actions) } },
  ) { innerPadding ->
    StepCrossfade(step) { RestoreStepContent(it, innerPadding, actions) }
  }
}

@Composable
private fun AnnounceEffect(workingText: StringResource?) {
  val screenReader = rememberScreenReader()
  val text = workingText?.let { stringResource(it) }
  SideEffect(text) { if (text != null) screenReader.announce(text) }
}

@Composable
private fun StepCrossfade(step: RestoreStep?, content: @Composable (RestoreStep) -> Unit) {
  if (step == null) return
  AnimatedContent(
    targetState = step,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    contentKey = { it::class },
  ) { content(it) }
}

@Composable
private fun RestoreStepContent(step: RestoreStep, innerPadding: PaddingValues, actions: RestoreActions) {
  when (step) {
    RestoreStep.Opening -> RestoreWorkingPage(Res.string.backup_restore_opening_file, innerPadding)
    is RestoreStep.EnteringPassword -> RestorePasswordStep(
      step = step,
      innerPadding = innerPadding,
      onChangePassword = actions.onChangePassword,
      onOpen = actions.onOpen,
    )
    is RestoreStep.FileRefused -> with(step.problem) { RestoreResultPage(icon, title, body, innerPadding) }
    RestoreStep.MedicationsUnreadable -> MedicationsUnreadableStep(innerPadding)
    is RestoreStep.Confirming -> RestoreConfirmationStep(step, innerPadding)
    RestoreStep.Restoring -> RestoreWorkingPage(Res.string.backup_restore_restoring, innerPadding)
    is RestoreStep.NothingRestored -> RestoreResultPage(
      icon = Res.drawable.ic_backup_sync_problem,
      title = Res.string.backup_restore_failed_title,
      body = Res.string.backup_restore_failed_body,
      innerPadding = innerPadding,
    )
  }
}

@Composable
private fun RestoreStepBar(step: RestoreStep, actions: RestoreActions) {
  when (step) {
    is RestoreStep.EnteringPassword -> BottomActionBar(
      label = stringResource(step.workingText ?: Res.string.backup_restore_open),
      enabled = !step.isChecking,
      isWorking = step.isChecking,
      onPress = actions.onOpen,
    )
    is RestoreStep.FileRefused -> FileRefusedBar(step.problem, actions)
    is RestoreStep.Confirming -> TwoButtonBar(
      outlinedLabel = Res.string.backup_restore_cancel,
      onOutlinedClick = actions.onClose,
      filledLabel = if (step.medicationsInTabs > 0) {
        Res.string.backup_restore_confirm_replace
      } else {
        Res.string.backup_restore_confirm
      },
      onFilledClick = actions.onRestore,
    )
    is RestoreStep.NothingRestored -> TwoButtonBar(
      outlinedLabel = Res.string.backup_close,
      onOutlinedClick = actions.onClose,
      filledLabel = Res.string.common_retry,
      onFilledClick = actions.onRestore,
    )
    RestoreStep.Opening, RestoreStep.Restoring, RestoreStep.MedicationsUnreadable -> Unit
  }
}

@Composable
private fun FileRefusedBar(problem: FileProblem, actions: RestoreActions) {
  when (problem) {
    FileProblem.CouldNotBeOpened ->
      ChooseAnotherFileBar(actions.onChooseAnother, Res.string.common_retry, actions.onOpenAgain)
    FileProblem.FromNewerTabs ->
      ChooseAnotherFileBar(actions.onChooseAnother, Res.string.backup_close, actions.onClose)
    FileProblem.Damaged, FileProblem.NotATabsBackup -> BottomActionBar(
      label = stringResource(Res.string.backup_restore_choose_another),
      enabled = true,
      isWorking = false,
      onPress = actions.onChooseAnother,
    )
  }
}

@Composable
private fun ChooseAnotherFileBar(onChooseAnother: () -> Unit, filledLabel: StringResource, onFilledClick: () -> Unit) {
  TwoButtonBar(Res.string.backup_restore_choose_another, onChooseAnother, filledLabel, onFilledClick)
}
