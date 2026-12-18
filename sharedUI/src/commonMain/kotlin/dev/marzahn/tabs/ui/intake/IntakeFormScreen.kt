package dev.marzahn.tabs.ui.intake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.home.formatAmountWithUnit
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.resources.intake_close
import dev.marzahn.tabs.ui.resources.intake_discard_body
import dev.marzahn.tabs.ui.resources.intake_discard_confirm
import dev.marzahn.tabs.ui.resources.intake_discard_keep
import dev.marzahn.tabs.ui.resources.intake_discard_title
import dev.marzahn.tabs.ui.resources.intake_edit_title
import dev.marzahn.tabs.ui.resources.intake_error_intake
import dev.marzahn.tabs.ui.resources.intake_error_medications
import dev.marzahn.tabs.ui.resources.intake_log_title
import dev.marzahn.tabs.ui.resources.intake_picker_cancel
import dev.marzahn.tabs.ui.resources.intake_picker_ok
import dev.marzahn.tabs.ui.resources.intake_remove
import dev.marzahn.tabs.ui.resources.intake_remove_body
import dev.marzahn.tabs.ui.resources.intake_remove_cancel
import dev.marzahn.tabs.ui.resources.intake_remove_confirm
import dev.marzahn.tabs.ui.resources.intake_remove_title
import dev.marzahn.tabs.ui.resources.intake_save
import dev.marzahn.tabs.ui.resources.intake_save_error
import dev.marzahn.tabs.ui.resources.intake_time_picker_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun IntakeFormScreen(
  viewModel: IntakeFormViewModel,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnClose by rememberUpdatedState(onClose)
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorText = stringResource(Res.string.intake_save_error)

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = true,
    onBackCompleted = viewModel::onRequestClose,
  )

  LaunchedEffect(viewModel) {
    viewModel.effects.collectLatest { effect ->
      when (effect) {
        IntakeEffect.Close -> currentOnClose()
        IntakeEffect.SaveFailed -> snackbarHostState.showSnackbar(saveErrorText)
      }
    }
  }

  IntakeFormContent(
    state = state,
    isEditRoute = viewModel.isEditRoute,
    is24Hour = rememberIs24HourFormat(),
    snackbarHostState = snackbarHostState,
    actions = remember(viewModel) { viewModel.formActions() },
    modifier = modifier,
  )
}

internal data class IntakeFormActions(
  val onClose: () -> Unit,
  val onSave: () -> Unit,
  val onSelectMedication: (Medication) -> Unit,
  val onAmountChange: (String) -> Unit,
  val onFractionToggle: (AmountFraction) -> Unit,
  val onTimeSelected: (LocalTime) -> Unit,
  val onRequestRemove: () -> Unit,
  val onDismissDialog: () -> Unit,
  val onConfirmDiscard: () -> Unit,
  val onConfirmRemove: () -> Unit,
)

private fun IntakeFormViewModel.formActions() = IntakeFormActions(
  onClose = ::onRequestClose,
  onSave = ::onSave,
  onSelectMedication = ::onMedicationSelected,
  onAmountChange = ::onAmountChange,
  onFractionToggle = ::onFractionToggle,
  onTimeSelected = ::onTimeSelected,
  onRequestRemove = ::onRequestRemove,
  onDismissDialog = ::onDismissDialog,
  onConfirmDiscard = ::onConfirmDiscard,
  onConfirmRemove = ::onConfirmRemove,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IntakeFormContent(
  state: IntakeUiState,
  isEditRoute: Boolean,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  actions: IntakeFormActions,
  modifier: Modifier = Modifier,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val form = state as? IntakeUiState.Form
  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(
              if (isEditRoute) Res.string.intake_edit_title else Res.string.intake_log_title,
            ),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(onClick = actions.onClose, enabled = form?.isSaving != true) {
            Icon(
              painter = painterResource(Res.drawable.ic_addmed_close),
              contentDescription = stringResource(Res.string.intake_close),
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
          scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        scrollBehavior = scrollBehavior,
      )
    },
    bottomBar = {
      if (form != null) {
        SaveBar(enabled = !form.isSaving, onSave = actions.onSave)
      }
    },
  ) { innerPadding ->
    when (state) {
      IntakeUiState.Loading -> Unit
      is IntakeUiState.Error -> LoadError(isEdit = state.isEdit, innerPadding = innerPadding)
      is IntakeUiState.Form -> IntakeFormBody(
        state = state,
        is24Hour = is24Hour,
        innerPadding = innerPadding,
        actions = actions,
      )
    }
  }
}

@Composable
private fun SaveBar(enabled: Boolean, onSave: () -> Unit) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = spacing.screenMargin, vertical = spacing.medium),
      contentAlignment = Alignment.Center,
    ) {
      Button(
        onClick = onSave,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier
          .widthIn(max = sizes.maxContentWidth)
          .fillMaxWidth()
          .heightIn(min = sizes.mainButtonHeight),
      ) {
        Text(text = stringResource(Res.string.intake_save))
      }
    }
  }
}

@Composable
private fun LoadError(isEdit: Boolean, innerPadding: PaddingValues) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(innerPadding)
      .padding(horizontal = TabsTheme.spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(
        if (isEdit) Res.string.intake_error_intake else Res.string.intake_error_medications,
      ),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun IntakeFormBody(
  state: IntakeUiState.Form,
  is24Hour: Boolean,
  innerPadding: PaddingValues,
  actions: IntakeFormActions,
) {
  val spacing = TabsTheme.spacing
  var isPickingTime by remember { mutableStateOf(false) }
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(innerPadding),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = TabsTheme.sizes.maxContentWidth)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = spacing.screenMargin, vertical = spacing.large),
      verticalArrangement = Arrangement.spacedBy(spacing.section),
    ) {
      MedicationSection(state = state, onSelect = actions.onSelectMedication)
      AmountSection(
        state = state,
        onAmountChange = actions.onAmountChange,
        onFractionToggle = actions.onFractionToggle,
      )
      TakenAtSection(time = state.time, is24Hour = is24Hour, onClick = { isPickingTime = true })
      if (state.isEdit) {
        RemoveButton(enabled = !state.isSaving, onClick = actions.onRequestRemove)
      }
    }
  }

  if (isPickingTime) {
    TabsTimePickerDialog(
      title = stringResource(Res.string.intake_time_picker_title),
      initialTime = state.time.time,
      is24Hour = is24Hour,
      confirmLabel = stringResource(Res.string.intake_picker_ok),
      cancelLabel = stringResource(Res.string.intake_picker_cancel),
      onDismiss = { isPickingTime = false },
      onConfirm = {
        actions.onTimeSelected(it)
        isPickingTime = false
      },
    )
  }
  IntakeDialogs(state = state, is24Hour = is24Hour, actions = actions)
}

@Composable
private fun RemoveButton(enabled: Boolean, onClick: () -> Unit) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    modifier = Modifier.heightIn(min = TabsTheme.sizes.inlineButtonHeight),
  ) {
    Icon(
      painter = painterResource(Res.drawable.ic_addmed_delete),
      contentDescription = null,
      modifier = Modifier.size(TabsTheme.sizes.buttonIcon),
    )
    Spacer(modifier = Modifier.width(TabsTheme.spacing.small))
    Text(text = stringResource(Res.string.intake_remove))
  }
}

@Composable
private fun IntakeDialogs(
  state: IntakeUiState.Form,
  is24Hour: Boolean,
  actions: IntakeFormActions,
) {
  when (state.dialog) {
    IntakeDialog.Discard -> ConfirmDialog(
      title = stringResource(Res.string.intake_discard_title),
      body = stringResource(Res.string.intake_discard_body),
      confirmLabel = stringResource(Res.string.intake_discard_confirm),
      dismissLabel = stringResource(Res.string.intake_discard_keep),
      onConfirm = actions.onConfirmDiscard,
      onDismiss = actions.onDismissDialog,
    )
    IntakeDialog.Remove -> state.saved?.let { saved ->
      ConfirmDialog(
        title = stringResource(Res.string.intake_remove_title),
        body = stringResource(
          Res.string.intake_remove_body,
          formatAmountWithUnit(saved.amount, saved.medication.unit),
          saved.medication.name,
          formatClockTime(saved.takenAt, is24Hour),
        ),
        confirmLabel = stringResource(Res.string.intake_remove_confirm),
        dismissLabel = stringResource(Res.string.intake_remove_cancel),
        onConfirm = actions.onConfirmRemove,
        onDismiss = actions.onDismissDialog,
      )
    }
    null -> Unit
  }
}

@Suppress("LongParameterList")
@Composable
private fun ConfirmDialog(
  title: String,
  body: String,
  confirmLabel: String,
  dismissLabel: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
  )
}
