package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_back
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.add_medication_title
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AddMedicationScreen(
  onClose: () -> Unit,
  onSaveComplete: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: AddMedicationViewModel = koinViewModel(),
  search: suspend (String) -> List<CatalogueEntry> = rememberCatalogueSearch(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnClose by rememberUpdatedState(onClose)
  val currentOnSaveComplete by rememberUpdatedState(onSaveComplete)
  val details by viewModel.showDetails.collectAsStateWithLifecycle()
  val saveFailures = remember(viewModel) { MutableSharedFlow<Unit>() }

  val query = rememberTextFieldState()
  val back = { viewModel.onEvent(AddMedicationEvent.RequestClose) }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = !details && state.interceptsSystemBack,
    onBackCompleted = back,
  )

  LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
      when (effect) {
        AddMedicationEffect.Saved -> currentOnSaveComplete()
        AddMedicationEffect.Dismissed -> currentOnClose()
        AddMedicationEffect.SaveFailed -> saveFailures.emit(Unit)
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
        val snackbarHostState = remember { SnackbarHostState() }
        val saveErrorText = stringResource(Res.string.add_medication_save_error)
        LaunchedEffect(saveFailures, saveErrorText) {
          saveFailures.collectLatest { snackbarHostState.showSnackbar(saveErrorText) }
        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddMedicationTopBar(
  title: String,
  scrollBehavior: TopAppBarScrollBehavior,
  closeEnabled: Boolean,
  onClose: () -> Unit,
  showBack: Boolean = false,
) {
  TopAppBar(
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
      )
    },
    navigationIcon = {
      IconButton(onClick = onClose, enabled = closeEnabled) {
        Icon(
          painter = painterResource(if (showBack) Res.drawable.ic_dose_back else Res.drawable.ic_addmed_close),
          contentDescription = stringResource(
            if (showBack) Res.string.add_medication_back else Res.string.add_medication_close,
          ),
        )
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
    scrollBehavior = scrollBehavior,
  )
}

@Composable
internal fun AddMedicationBottomBar(
  enabled: Boolean,
  onSave: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(
          start = spacing.screenMargin,
          top = spacing.medium,
          end = spacing.screenMargin,
          bottom = spacing.medium,
        ),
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
        Text(text = stringResource(Res.string.add_medication_save))
      }
    }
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
  val spacing = TabsTheme.spacing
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
        .padding(
          horizontal = spacing.screenMargin,
          vertical = spacing.large,
        ),
      verticalArrangement = Arrangement.spacedBy(spacing.section),
    ) {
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
  val savedName = state.savedMedicationName ?: return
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
    )
    null -> Unit
  }
}
