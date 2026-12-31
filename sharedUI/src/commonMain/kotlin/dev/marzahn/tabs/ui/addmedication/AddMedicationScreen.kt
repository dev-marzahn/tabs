package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.navigation.MovingScreens
import dev.marzahn.tabs.ui.navigation.PageMovement
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.untouchableDuring
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.add_medication_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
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
  SystemBackHandler(isEnabled = !details && state.interceptsSystemBack, onBack = back)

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

  val findScroll = TopAppBarDefaults.pinnedScrollBehavior()
  val detailsScroll = key(details) { TopAppBarDefaults.pinnedScrollBehavior() }
  val movement = remember { PageMovement() }
  MedicationFormHost(
    title = stringResource(Res.string.add_medication_title),
    form = state.takeIf { details },
    snackbarHostState = snackbarHostState,
    onEvent = viewModel::onEvent,
    modifier = modifier.untouchableDuring(movement),
    scrollBehavior = if (details) detailsScroll else findScroll,
  ) { innerPadding, context ->
    val steps = rememberDecoratedNavEntries(
      backStack = if (details) AddStep.entries else listOf(AddStep.Find),
      entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
      entryProvider = entryProvider {
        entry(AddStep.Find) { FindMedication(query, search, onChoose = viewModel::choose) }
        entry(AddStep.Details) {
          SystemBackHandler(isEnabled = state.isSaving, onBack = back)
          AddMedicationFormBody(state, context, innerPadding = PaddingValues())
        }
      },
    )
    MovingScreens(steps, back, movement, Modifier.padding(innerPadding))
  }
  DiscardMedicationDialog(state, viewModel::onEvent)
}

private enum class AddStep { Find, Details }

@Composable
internal fun AddMedicationFormBody(
  state: AddMedicationUiState,
  context: MedicationFormContext,
  innerPadding: PaddingValues,
) {
  val focusRegistry = context.focusRegistry
  val onEvent = context.onEvent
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
      ScheduleSection(state, context, onPickTime = { context.onOpenPicker(ActivePicker.Time(it)) })
      DaysSection(state, focusRegistry, onEvent)
      DatesSection(
        state = state,
        focusRegistry = focusRegistry,
        onPickStartDate = { context.onOpenPicker(ActivePicker.StartDate) },
        onPickEndDate = { context.onOpenPicker(ActivePicker.EndDate) },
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
        ScheduleTimePickerDialog(
          initialTime = entry.time,
          is24Hour = is24Hour,
          onDismiss = onDismissPicker,
          onConfirm = { pickedTime ->
            onEvent(AddMedicationEvent.TimeSelected(entry.id, pickedTime))
            onDismissPicker()
          },
        )
      }
    }
    ActivePicker.StartDate -> ScheduleDatePickerDialog(
      initialDate = state.startDate,
      minDate = minDate,
      onDismiss = onDismissPicker,
      onConfirm = { pickedDate ->
        onEvent(AddMedicationEvent.StartDateSelected(pickedDate))
        onDismissPicker()
      },
    )
    ActivePicker.EndDate -> ScheduleDatePickerDialog(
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
