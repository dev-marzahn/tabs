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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.add_medication_save_error
import dev.marzahn.tabs.ui.resources.add_medication_title
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private sealed interface ActivePicker {
  data class Time(val entryId: Int) : ActivePicker
  data object StartDate : ActivePicker
  data object EndDate : ActivePicker
}

@Composable
fun AddMedicationScreen(
  onClose: () -> Unit,
  onSaveComplete: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: AddMedicationViewModel = koinViewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnClose by rememberUpdatedState(onClose)
  val currentOnSaveComplete by rememberUpdatedState(onSaveComplete)
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorText = stringResource(Res.string.add_medication_save_error)
  val is24Hour = rememberIs24HourFormat()

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.interceptsSystemBack,
    onBackCompleted = { viewModel.onEvent(AddMedicationEvent.RequestClose) },
  )

  LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
      when (effect) {
        AddMedicationEffect.Saved -> currentOnSaveComplete()
        AddMedicationEffect.Dismissed -> currentOnClose()
        AddMedicationEffect.SaveFailed -> snackbarHostState.showSnackbar(saveErrorText)
      }
    }
  }

  AddMedicationContent(
    state = state,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onEvent = viewModel::onEvent,
    modifier = modifier,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddMedicationContent(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val focusRegistry = remember { AddMedicationFocusRegistry() }
  val currentOnEvent by rememberUpdatedState(onEvent)
  var activePicker by remember { mutableStateOf<ActivePicker?>(null) }

  LaunchedEffect(state.focusRequest) {
    val request = state.focusRequest ?: return@LaunchedEffect
    focusRegistry.scrollAndFocus(request.target)
    currentOnEvent(AddMedicationEvent.FocusHandled)
  }

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      AddMedicationTopBar(
        scrollBehavior = scrollBehavior,
        closeEnabled = !state.isSaving,
        onClose = { onEvent(AddMedicationEvent.RequestClose) },
      )
    },
    bottomBar = {
      AddMedicationBottomBar(
        enabled = !state.isSaving,
        onSave = { onEvent(AddMedicationEvent.Save) },
      )
    },
  ) { innerPadding ->
    AddMedicationFormBody(
      state = state,
      is24Hour = is24Hour,
      innerPadding = innerPadding,
      focusRegistry = focusRegistry,
      onOpenPicker = { activePicker = it },
      onEvent = onEvent,
    )
  }

  AddMedicationActiveDialogs(
    state = state,
    is24Hour = is24Hour,
    activePicker = activePicker,
    onDismissPicker = { activePicker = null },
    onEvent = onEvent,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMedicationTopBar(
  scrollBehavior: TopAppBarScrollBehavior,
  closeEnabled: Boolean,
  onClose: () -> Unit,
) {
  TopAppBar(
    title = {
      Text(
        text = stringResource(Res.string.add_medication_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    navigationIcon = {
      IconButton(onClick = onClose, enabled = closeEnabled) {
        Icon(
          painter = painterResource(Res.drawable.ic_addmed_close),
          contentDescription = stringResource(Res.string.add_medication_close),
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
private fun AddMedicationBottomBar(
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

@Composable
private fun AddMedicationFormBody(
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
  }
}

@Composable
private fun AddMedicationActiveDialogs(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  activePicker: ActivePicker?,
  onDismissPicker: () -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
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
      onDismiss = onDismissPicker,
      onConfirm = { pickedDate ->
        onEvent(AddMedicationEvent.StartDateSelected(pickedDate))
        onDismissPicker()
      },
    )
    ActivePicker.EndDate -> ScheduleDatePickerDialog(
      initialDate = state.endDate ?: state.startDate,
      onDismiss = onDismissPicker,
      onConfirm = { pickedDate ->
        onEvent(AddMedicationEvent.EndDateSelected(pickedDate))
        onDismissPicker()
      },
    )
    null -> Unit
  }

  if (state.showDiscardDialog) {
    DiscardMedicationDialog(
      onKeepEditing = { onEvent(AddMedicationEvent.DismissDiscard) },
      onDiscard = { onEvent(AddMedicationEvent.ConfirmDiscard) },
    )
  }
}
