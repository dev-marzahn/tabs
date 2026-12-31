package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import dev.marzahn.tabs.ui.resources.add_medication_title
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val DEFAULT_PICKER_HOUR = 8

@Composable
fun AddMedicationScreen(
  onClose: () -> Unit,
  onSaveComplete: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: AddMedicationViewModel = koinViewModel(),
  search: suspend (String) -> List<CatalogueEntry> = rememberCatalogueSearch(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val details by viewModel.showDetails.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  val query = rememberTextFieldState()
  val back = { viewModel.onEvent(AddMedicationEvent.RequestClose) }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = !details && state.interceptsSystemBack,
    onBackCompleted = back,
  )

  key(details) {
    CollectEffects(viewModel.effects) { effect ->
      when (effect) {
        AddMedicationEffect.Saved -> onSaveComplete()
        AddMedicationEffect.Dismissed -> onClose()
        AddMedicationEffect.SaveFailed -> launch {
          snackbarHostState.showSnackbar(getString(Res.string.add_medication_save_error))
        }
      }
    }
  }

  NavDisplay(
    backStack = if (details) AddStep.entries else listOf(AddStep.Find),
    modifier = modifier,
    onBack = back,
    entryProvider = entryProvider {
      entry(AddStep.Find) {
        FindMedication(query, search, onClose = back, onChoose = viewModel::choose)
      }
      entry(AddStep.Details) {
        AddMedicationContent(state, rememberIs24HourFormat(), snackbarHostState, viewModel::onEvent)
      }
    },
  )
  DiscardMedicationDialog(state, viewModel::onEvent)
}

private enum class AddStep { Find, Details }

@Composable
internal fun AddMedicationContent(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  MedicationFormHost(
    title = stringResource(Res.string.add_medication_title),
    form = state,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onEvent = onEvent,
    modifier = modifier,
  ) { innerPadding, focusRegistry, onOpenPicker ->
    AddMedicationFormBody(
      state = state,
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
internal fun AddMedicationFormBody(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  innerPadding: PaddingValues,
  focusRegistry: AddMedicationFocusRegistry,
  onOpenPicker: (ActivePicker) -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  FormScrollColumn(innerPadding = innerPadding) {
    (state.mode as? MedicationFormMode.Edit)?.let { edit ->
      StockSection(edit, state.isUnitChanged, onOpen = { onEvent(AddMedicationEvent.OpenStock) })
    }
    MedicationSection(state, focusRegistry, onEvent)
    if (!state.isEditMode) {
      WhenSection(
        isAsNeeded = state.isAsNeeded,
        onSelect = { onEvent(AddMedicationEvent.ScheduleKindSelected(it)) },
      )
    }
    if (!state.isAsNeeded) {
      ScheduleSection(
        state = state,
        is24Hour = is24Hour,
        focusRegistry = focusRegistry,
        onPickTime = { onOpenPicker(ActivePicker.Time(it)) },
        onEvent = onEvent,
      )
      DaysSection(state, focusRegistry, onEvent)
      DatesSection(
        state = state,
        focusRegistry = focusRegistry,
        onPickStartDate = { onOpenPicker(ActivePicker.StartDate) },
        onPickEndDate = { onOpenPicker(ActivePicker.EndDate) },
        onClearEndDate = { onEvent(AddMedicationEvent.ClearEndDate) },
      )
    }
    if (state.isEditMode) {
      ArchiveDeleteSection(
        canDelete = state.canDelete,
        enabled = !state.isSaving,
        onArchive = { onEvent(AddMedicationEvent.RequestArchive) },
        onDelete = { onEvent(AddMedicationEvent.RequestDelete) },
      )
    }
  }
}

@Composable
internal fun AddMedicationActiveDialogs(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  activePicker: ActivePicker?,
  onDismissPicker: () -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  val minDate = if (state.isEditMode) state.today else null
  when (activePicker) {
    is ActivePicker.Time -> {
      val entry = state.times.find { it.id == activePicker.entryId }
      if (entry != null) {
        TabsTimePickerDialog(
          title = stringResource(Res.string.add_medication_time_picker_title),
          initialTime = entry.time ?: LocalTime(DEFAULT_PICKER_HOUR, 0),
          is24Hour = is24Hour,
          onDismiss = onDismissPicker,
          onConfirm = { pickedTime ->
            onEvent(AddMedicationEvent.TimeSelected(entry.id, pickedTime))
            onDismissPicker()
          },
        )
      }
    }
    ActivePicker.StartDate -> TabsDatePickerDialog(
      initialDate = state.startDate,
      minDate = minDate,
      onDismiss = onDismissPicker,
      onConfirm = { pickedDate ->
        onEvent(AddMedicationEvent.StartDateSelected(pickedDate))
        onDismissPicker()
      },
    )
    ActivePicker.EndDate -> TabsDatePickerDialog(
      initialDate = state.endDate ?: state.startDate,
      minDate = minDate,
      onDismiss = onDismissPicker,
      onConfirm = { pickedDate ->
        onEvent(AddMedicationEvent.EndDateSelected(pickedDate))
        onDismissPicker()
      },
    )
    null -> Unit
  }
}

@Composable
internal fun EditMedicationActionDialogs(
  state: AddMedicationUiState,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  val edit = state.mode as? MedicationFormMode.Edit ?: return
  val savedName = edit.savedMedication.name
  when (state.pendingAction) {
    EditMedicationPendingAction.Archive -> ArchiveMedicationDialog(
      medicationName = savedName,
      onCancel = { onEvent(AddMedicationEvent.DismissActionDialog) },
      onConfirm = { onEvent(AddMedicationEvent.ConfirmArchive) },
    )
    EditMedicationPendingAction.Delete -> DeleteMedicationDialog(
      medicationName = savedName,
      onCancel = { onEvent(AddMedicationEvent.DismissActionDialog) },
      onConfirm = { onEvent(AddMedicationEvent.ConfirmDelete) },
      body = deleteDialogBody(edit.savedMedication.isAsNeeded, hasStock = edit.stockLevel != null),
    )
    null -> Unit
  }
}
