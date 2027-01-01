package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.EmptyState
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.MedicationBadge
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.ScreenScaffold
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonSize
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.TopBarAction
import dev.marzahn.tabs.ui.common.asOnlyLayer
import dev.marzahn.tabs.ui.common.centeredContentWidth
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.ic_addmed_info
import dev.marzahn.tabs.ui.resources.ic_home_add
import dev.marzahn.tabs.ui.resources.about_title
import dev.marzahn.tabs.ui.resources.medications_empty_add_button
import dev.marzahn.tabs.ui.resources.medications_empty_body
import dev.marzahn.tabs.ui.resources.medications_empty_title
import dev.marzahn.tabs.ui.resources.medications_error_message
import dev.marzahn.tabs.ui.resources.medications_title
import dev.marzahn.tabs.ui.stock.StockNoticeSnackbarEffect
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import dev.marzahn.tabs.ui.addmedication.EditMedicationSnackbarEffect

@Composable
fun MedicationsScreen(
  onBack: () -> Unit,
  onOpenAbout: () -> Unit,
  onEditMedication: (Long) -> Unit,
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: MedicationsViewModel = koinViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val restoreNotice by viewModel.restoreNotice.collectAsStateWithLifecycle()
  val is24Hour = rememberIs24HourFormat()
  key(viewModel) {
    InFrontEffect(Unit) { viewModel.showInFront(true) }
    DisposableEffect(Unit) {
      onDispose { viewModel.showInFront(false) }
    }
  }

  MedicationsScreenContent(
    uiState = uiState,
    restoreNotice = restoreNotice,
    is24Hour = is24Hour,
    onBack = onBack,
    onOpenAbout = onOpenAbout,
    onEditMedication = onEditMedication,
    onAddMedication = onAddMedication,
    onRestore = viewModel::restore,
    onRetryReminder = viewModel::retryReminderScheduling,
    onDismissNotice = viewModel::dismissRestoreNotice,
    modifier = modifier,
  )
}

@Suppress("LongParameterList")
@Composable
internal fun MedicationsScreenContent(
  uiState: MedicationsUiState,
  restoreNotice: RestoreNotice?,
  is24Hour: Boolean,
  onBack: () -> Unit,
  onOpenAbout: () -> Unit,
  onEditMedication: (Long) -> Unit,
  onAddMedication: () -> Unit,
  onRestore: (Medication) -> Unit,
  onRetryReminder: suspend (Long) -> Boolean,
  onDismissNotice: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  var hasComeToFront by remember { mutableStateOf(false) }

  InFrontEffect(Unit) { hasComeToFront = true }
  if (hasComeToFront) EditMedicationSnackbarEffect(Medications, snackbarHostState.asOnlyLayer(), is24Hour)
  StockNoticeSnackbarEffect(Medications, snackbarHostState)
  RestoreNoticeSnackbarEffect(
    notice = restoreNotice,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onRetryReminder = onRetryReminder,
    onDismissNotice = onDismissNotice,
  )

  ScreenScaffold(
    title = Res.string.medications_title,
    onBack = onBack,
    snackbarHostState = snackbarHostState,
    modifier = modifier.fillMaxSize(),
    actions = { TopBarAction(Res.drawable.ic_addmed_info, Res.string.about_title, onOpenAbout) },
  ) { innerPadding ->
    MedicationsScaffoldBody(
      uiState = uiState,
      is24Hour = is24Hour,
      onAddMedication = onAddMedication,
      rowActions = MedicationRowActions(onEditMedication, onRestore),
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .centeredContentWidth()
        .fillMaxWidth(),
    )
  }
}

@Composable
private fun RestoreNoticeSnackbarEffect(
  notice: RestoreNotice?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onRetryReminder: suspend (Long) -> Boolean,
  onDismissNotice: (Long) -> Unit,
) {
  if (notice == null) return
  val message = formatRestoreMessage(notice, is24Hour)
  val retryLabel = stringResource(Res.string.common_retry)
  val currentRetry by rememberUpdatedState(onRetryReminder)
  val currentDismiss by rememberUpdatedState(onDismissNotice)

  val spec = notice.outcome.snackbarSpec()
  LaunchedEffect(notice.id, message, spec, retryLabel) {
    snackbarHostState.showRestoreSnackbar(
      spec, message, retryLabel,
      ReminderSnackbarCallbacks(
        onRetryReminder = { currentRetry(notice.medicationId) },
        onFinished = { currentDismiss(notice.id) },
      ),
    )
  }
}

private enum class RestoreSnackbarSpec { Success, DismissOnly, RetryReminder }

private fun RestoreOutcome.snackbarSpec(): RestoreSnackbarSpec = when (this) {
  RestoreOutcome.RestoreFailed, RestoreOutcome.NextDoseUnavailable -> RestoreSnackbarSpec.DismissOnly
  RestoreOutcome.ReminderFailed -> RestoreSnackbarSpec.RetryReminder
  RestoreOutcome.AsNeeded, RestoreOutcome.ScheduleEnded, is RestoreOutcome.Scheduled -> RestoreSnackbarSpec.Success
}

private suspend fun SnackbarHostState.showRestoreSnackbar(
  spec: RestoreSnackbarSpec,
  message: String,
  retryLabel: String,
  callbacks: ReminderSnackbarCallbacks,
) {
  if (spec == RestoreSnackbarSpec.DismissOnly) {
    showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Indefinite)
    callbacks.onFinished()
    return
  }
  runReminderSnackbar(
    reminderScheduledInitially = spec == RestoreSnackbarSpec.Success,
    currentSuccessMessage = { message.takeIf { spec == RestoreSnackbarSpec.Success } },
    failedMessage = message,
    retryLabel = retryLabel,
    show = asOnlyLayer()::showReminderSnackbar,
    callbacks = callbacks,
  )
}

@Composable
private fun MedicationsScaffoldBody(
  uiState: MedicationsUiState,
  is24Hour: Boolean,
  onAddMedication: () -> Unit,
  rowActions: MedicationRowActions,
  modifier: Modifier = Modifier,
) {
  when (uiState) {
    MedicationsUiState.Loading -> Unit
    MedicationsUiState.Error -> MedicationsErrorState(modifier)
    is MedicationsUiState.Content ->
      if (uiState.isEmpty) {
        EmptyMedicationsState(onAddMedication, modifier)
      } else {
        MedicationsList(uiState, is24Hour, rowActions, modifier)
      }
  }
}

@Composable
private fun EmptyMedicationsState(
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
) {
  EmptyState(
    title = stringResource(Res.string.medications_empty_title),
    body = stringResource(Res.string.medications_empty_body),
    modifier = modifier,
    action = {
      TabsButton(
        label = stringResource(Res.string.medications_empty_add_button),
        onClick = onAddMedication,
        style = TabsButtonStyle.Filled,
        size = TabsButtonSize.Medium,
        icon = Res.drawable.ic_home_add,
      )
    },
  ) {
    MedicationBadge(BadgeTone.Primary)
  }
}

@Composable
private fun MedicationsErrorState(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.padding(horizontal = TabsTheme.spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(Res.string.medications_error_message),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
  }
}
