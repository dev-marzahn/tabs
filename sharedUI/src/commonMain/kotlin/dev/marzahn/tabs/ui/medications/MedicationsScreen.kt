package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.resources.ic_home_add
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.resources.medications_archived_header
import dev.marzahn.tabs.ui.resources.medications_back_content_description
import dev.marzahn.tabs.ui.resources.medications_empty_add_button
import dev.marzahn.tabs.ui.resources.medications_empty_body
import dev.marzahn.tabs.ui.resources.medications_empty_title
import dev.marzahn.tabs.ui.resources.medications_error_message
import dev.marzahn.tabs.ui.resources.medications_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.EditMedicationSnackbarEffect

@Composable
fun MedicationsScreen(
  onBack: () -> Unit,
  onEditMedication: (Long) -> Unit,
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: MedicationsViewModel = koinViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val restoreNotice by viewModel.restoreNotice.collectAsStateWithLifecycle()
  val is24Hour = rememberIs24HourFormat()

  MedicationsScreenContent(
    uiState = uiState,
    restoreNotice = restoreNotice,
    is24Hour = is24Hour,
    onBack = onBack,
    onEditMedication = onEditMedication,
    onAddMedication = onAddMedication,
    onRestore = viewModel::restore,
    onRetryReminder = viewModel::retryReminderScheduling,
    onDismissNotice = viewModel::dismissRestoreNotice,
    modifier = modifier,
  )
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationsScreenContent(
  uiState: MedicationsUiState,
  restoreNotice: RestoreNotice?,
  is24Hour: Boolean,
  onBack: () -> Unit,
  onEditMedication: (Long) -> Unit,
  onAddMedication: () -> Unit,
  onRestore: (Medication) -> Unit,
  onRetryReminder: suspend (Long) -> Boolean,
  onDismissNotice: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val snackbarHostState = remember { SnackbarHostState() }

  EditMedicationSnackbarEffect(koinInject<EditMedicationNoticeHolder>(), snackbarHostState, is24Hour)
  RestoreNoticeSnackbarEffect(
    notice = restoreNotice,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onRetryReminder = onRetryReminder,
    onDismissNotice = onDismissNotice,
  )

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      if (uiState !is MedicationsUiState.Loading) {
        MedicationsTopBar(onBack = onBack, scrollBehavior = scrollBehavior)
      }
    },
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    MedicationsScaffoldBody(
      uiState = uiState,
      is24Hour = is24Hour,
      onEditMedication = onEditMedication,
      onAddMedication = onAddMedication,
      onRestore = onRestore,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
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
    show = this::showReminderSnackbar,
    callbacks = callbacks,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicationsTopBar(
  onBack: () -> Unit,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  TopAppBar(
    title = {
      Text(
        text = stringResource(Res.string.medications_title),
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(
          painter = painterResource(Res.drawable.ic_dose_back),
          contentDescription = stringResource(Res.string.medications_back_content_description),
        )
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
      titleContentColor = MaterialTheme.colorScheme.onSurface,
      navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
    ),
    scrollBehavior = scrollBehavior,
  )
}

@Composable
private fun MedicationsScaffoldBody(
  uiState: MedicationsUiState,
  is24Hour: Boolean,
  onEditMedication: (Long) -> Unit,
  onAddMedication: () -> Unit,
  onRestore: (Medication) -> Unit,
  modifier: Modifier = Modifier,
) {
  val maxWidth = TabsTheme.sizes.maxContentWidth
  Box(
    modifier = modifier,
    contentAlignment = Alignment.TopCenter,
  ) {
    when (uiState) {
      MedicationsUiState.Loading -> Unit
      MedicationsUiState.Error -> MedicationsErrorState(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = maxWidth),
      )
      is MedicationsUiState.Content -> {
        if (uiState.isEmpty) {
          EmptyMedicationsState(
            onAddMedication = onAddMedication,
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = maxWidth),
          )
        } else {
          MedicationsList(
            state = uiState,
            is24Hour = is24Hour,
            onEditMedication = onEditMedication,
            onRestore = onRestore,
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = maxWidth),
          )
        }
      }
    }
  }
}

@Composable
private fun MedicationsList(
  state: MedicationsUiState.Content,
  is24Hour: Boolean,
  onEditMedication: (Long) -> Unit,
  onRestore: (Medication) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(
      start = spacing.screenMargin,
      end = spacing.screenMargin,
      top = spacing.small,
      bottom = spacing.extraExtraLarge,
    ),
    verticalArrangement = Arrangement.spacedBy(spacing.hairline),
  ) {
    itemsIndexed(
      items = state.active,
      key = { _, item -> "active-${item.medication.id}" },
    ) { index, item ->
      ActiveMedicationRow(
        item = item,
        shape = segmentedItemShape(index, state.active.size),
        is24Hour = is24Hour,
        onClick = { onEditMedication(item.medication.id) },
      )
    }

    if (state.archived.isNotEmpty()) {
      item(key = "archived-header") {
        Text(
          text = stringResource(Res.string.medications_archived_header),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              top = if (state.active.isNotEmpty()) spacing.extraLarge else spacing.small,
              bottom = spacing.small,
            ),
        )
      }

      itemsIndexed(
        items = state.archived,
        key = { _, item -> "archived-${item.medication.id}" },
      ) { index, item ->
        ArchivedMedicationRow(
          item = item,
          shape = segmentedItemShape(index, state.archived.size),
          isRestoring = item.medication.id in state.restoringIds,
          onRestore = { onRestore(item.medication) },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyMedicationsState(
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Box(
    modifier = modifier.padding(horizontal = spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        modifier = Modifier
          .size(sizes.heroBadge)
          .clip(MaterialShapes.Pill.toShape())
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_medication),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(sizes.heroIcon),
        )
      }
      Spacer(modifier = Modifier.height(spacing.extraExtraLarge))
      Text(
        text = stringResource(Res.string.medications_empty_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(spacing.small))
      Text(
        text = stringResource(Res.string.medications_empty_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = sizes.emptyBodyMaxWidth),
      )
      Spacer(modifier = Modifier.height(spacing.extraExtraLarge))
      Button(
        onClick = onAddMedication,
        modifier = Modifier.heightIn(min = sizes.mainButtonHeight),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_home_add),
          contentDescription = null,
          modifier = Modifier.size(sizes.buttonIcon),
        )
        Spacer(modifier = Modifier.width(spacing.small))
        Text(text = stringResource(Res.string.medications_empty_add_button))
      }
    }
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
