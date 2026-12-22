package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.edit_medication_read_error
import dev.marzahn.tabs.ui.resources.edit_medication_title
import dev.marzahn.tabs.ui.stock.StockNoticePlace
import dev.marzahn.tabs.ui.stock.StockNoticeSnackbarEffect
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun EditMedicationScreen(
  medicationId: Long,
  onClose: () -> Unit,
  onFinish: () -> Unit,
  onSetStock: () -> Unit,
  onShowStock: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: EditMedicationViewModel = koinViewModel(
    key = "edit-medication-$medicationId",
    parameters = { parametersOf(medicationId) },
  ),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorText = stringResource(Res.string.add_medication_save_error)
  val is24Hour = rememberIs24HourFormat()

  val readyForm = (uiState as? EditMedicationUiState.Ready)?.form
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = readyForm?.interceptsSystemBack == true,
    onBackCompleted = { viewModel.onEvent(AddMedicationEvent.RequestClose) },
  )

  LifecycleResumeEffect(viewModel) {
    viewModel.onResume()
    onPauseOrDispose { }
  }

  CollectEffects(viewModel.effects) { effect ->
    when (effect) {
      EditMedicationEffect.Finished -> onFinish()
      EditMedicationEffect.Dismissed -> onClose()
      EditMedicationEffect.SaveFailed -> launch { snackbarHostState.showSnackbar(saveErrorText) }
      EditMedicationEffect.SetStock -> onSetStock()
      EditMedicationEffect.ShowStock -> onShowStock()
    }
  }
  StockNoticeSnackbarEffect(StockNoticePlace.EditMedication, snackbarHostState)

  EditMedicationContent(
    uiState = uiState,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onEvent = viewModel::onEvent,
    modifier = modifier,
  )
  if (readyForm != null) {
    DiscardMedicationDialog(readyForm, viewModel::onEvent)
    EditMedicationActionDialogs(readyForm, viewModel::onEvent)
  }
}

@Composable
internal fun EditMedicationContent(
  uiState: EditMedicationUiState,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  MedicationFormHost(
    title = stringResource(Res.string.edit_medication_title),
    form = (uiState as? EditMedicationUiState.Ready)?.form,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onEvent = onEvent,
    modifier = modifier,
  ) { innerPadding, focusRegistry, onOpenPicker ->
    EditMedicationScaffoldBody(
      uiState = uiState,
      is24Hour = is24Hour,
      innerPadding = innerPadding,
      focusRegistry = focusRegistry,
      onOpenPicker = onOpenPicker,
      onEvent = onEvent,
    )
  }
}

@Suppress("LongParameterList")
@Composable
private fun EditMedicationScaffoldBody(
  uiState: EditMedicationUiState,
  is24Hour: Boolean,
  innerPadding: PaddingValues,
  focusRegistry: AddMedicationFocusRegistry,
  onOpenPicker: (ActivePicker) -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  when (uiState) {
    EditMedicationUiState.Loading -> Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
    EditMedicationUiState.Error -> EditMedicationErrorBody(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
    is EditMedicationUiState.Ready -> AddMedicationFormBody(
      state = uiState.form,
      is24Hour = is24Hour,
      innerPadding = innerPadding,
      focusRegistry = focusRegistry,
      onOpenPicker = onOpenPicker,
      onEvent = onEvent,
    )
  }
}

@Composable
private fun EditMedicationErrorBody(modifier: Modifier = Modifier) {
  val spacing = TabsTheme.spacing
  Box(
    modifier = modifier,
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(
      modifier = Modifier
        .widthIn(max = TabsTheme.sizes.maxContentWidth)
        .fillMaxWidth()
        .padding(horizontal = spacing.screenMargin, vertical = spacing.large),
    ) {
      Text(
        text = stringResource(Res.string.edit_medication_read_error),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
