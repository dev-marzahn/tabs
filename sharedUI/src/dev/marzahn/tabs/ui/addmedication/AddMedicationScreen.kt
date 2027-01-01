package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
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
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.navigation.HoldTodayBackWhile
import dev.marzahn.tabs.ui.navigation.MovingScreens
import dev.marzahn.tabs.ui.navigation.ScreenChange
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.untouchableWhile
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import dev.marzahn.tabs.ui.resources.add_medication_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val DEFAULT_PICKER_HOUR = 8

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
  HoldTodayBackWhile(state.isSaving)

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

  val steps = if (details) AddStep.entries else listOf(AddStep.Find)
  val stepInFront = steps.last().name
  val change = remember { ScreenChange(stepInFront) }
  val showsDetails = change.screenInFrontOnTheWayTo(stepInFront) == AddStep.Details.name
  val findScroll = TopAppBarDefaults.pinnedScrollBehavior()
  val detailsScroll = key(showsDetails) { TopAppBarDefaults.pinnedScrollBehavior() }
  MedicationFormHost(
    title = stringResource(Res.string.add_medication_title),
    form = state.takeIf { showsDetails },
    snackbarHostState = snackbarHostState,
    onEvent = viewModel::onEvent,
    modifier = modifier.untouchableWhile(change.isUnderway),
    scrollBehavior = if (showsDetails) detailsScroll else findScroll,
  ) { innerPadding, context ->
    val entries = rememberDecoratedNavEntries(
      backStack = steps,
      entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
      entryProvider = entryProvider {
        entry(AddStep.Find, contentKey = AddStep.Find.name) {
          FindMedication(query, search, onChoose = viewModel::choose)
        }
        entry(AddStep.Details, contentKey = AddStep.Details.name) {
          SystemBackHandler(isEnabled = state.isSaving, onBack = back)
          AddMedicationFormBody(state, context, innerPadding = PaddingValues())
        }
      },
    )
    MovingScreens(entries, back, change, Modifier.padding(innerPadding).consumeWindowInsets(innerPadding))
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
  val onEvent = context.onEvent
  FormScrollColumn(innerPadding = innerPadding) {
    (state.mode as? MedicationFormMode.Edit)?.let { edit ->
      StockSection(edit, state.isUnitChanged, onOpen = { onEvent(AddMedicationEvent.OpenStock) })
    }
    MedicationSection(state, context)
    if (!state.isEditMode) {
      WhenAndScheduleSections(
        isAsNeeded = state.isAsNeeded,
        onSelect = { onEvent(AddMedicationEvent.ScheduleKindSelected(it)) },
      ) { ScheduleSections(context, state, it) }
    } else {
      if (!state.isAsNeeded) ScheduleSections(context, state)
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
private fun ScheduleSections(
  context: MedicationFormContext,
  state: AddMedicationUiState,
  modifier: Modifier = Modifier,
) = Column(modifier, verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.section)) {
  ScheduleSection(state, context, onPickTime = { context.onOpenPicker(ActivePicker.Time(it)) })
  DaysSection(state, context)
  DatesSection(
    state = state,
    focusRegistry = context.focusRegistry,
    onPickStartDate = { context.onOpenPicker(ActivePicker.StartDate) },
    onPickEndDate = { context.onOpenPicker(ActivePicker.EndDate) },
    onClearEndDate = { context.onEvent(AddMedicationEvent.ClearEndDate) },
  )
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
