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
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.HoldTodayBackWhile
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.edit_medication_read_error
import dev.marzahn.tabs.ui.resources.edit_medication_title
import dev.marzahn.tabs.ui.stock.StockNoticeSnackbarEffect
import dev.marzahn.tabs.ui.theme.TabsTheme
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

  val readyForm = (uiState as? EditMedicationUiState.Ready)?.form
  SystemBackHandler(isEnabled = readyForm?.interceptsSystemBack == true) {
    viewModel.onEvent(AddMedicationEvent.RequestClose)
  }
  HoldTodayBackWhile(readyForm?.isSaving == true)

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
  StockNoticeSnackbarEffect(EditMedication(medicationId), snackbarHostState)

  MedicationFormHost(
    title = stringResource(Res.string.edit_medication_title),
    form = readyForm,
    snackbarHostState = snackbarHostState,
    onEvent = viewModel::onEvent,
    modifier = modifier,
  ) { innerPadding, context -> EditMedicationBody(uiState, context, innerPadding) }
  if (readyForm != null) {
    DiscardMedicationDialog(readyForm, viewModel::onEvent)
    EditMedicationActionDialogs(readyForm, viewModel::onEvent)
  }
}

@Composable
private fun EditMedicationBody(
  uiState: EditMedicationUiState,
  context: MedicationFormContext,
  innerPadding: PaddingValues,
) {
  when (uiState) {
    EditMedicationUiState.Loading -> Box(Modifier.fillMaxSize().padding(innerPadding))
    EditMedicationUiState.Error -> EditMedicationErrorBody(Modifier.fillMaxSize().padding(innerPadding))
    is EditMedicationUiState.Ready -> AddMedicationFormBody(uiState.form, context, innerPadding)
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
