package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_back
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationFormHost(
  title: String,
  form: AddMedicationUiState?,
  snackbarHostState: SnackbarHostState,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
  scrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
  body: @Composable (innerPadding: PaddingValues, context: MedicationFormContext) -> Unit,
) {
  val is24Hour = rememberIs24HourFormat()
  val currentOnEvent by rememberUpdatedState(onEvent)
  var activePicker by retain { mutableStateOf<ActivePicker?>(null) }
  val focusRegistry = remember { AddMedicationFocusRegistry() }
  val context = remember(is24Hour) {
    MedicationFormContext(
      is24Hour = is24Hour,
      focusRegistry = focusRegistry,
      onOpenPicker = { activePicker = it },
      onEvent = { currentOnEvent(it) },
    )
  }

  LaunchedEffect(form?.focusRequest) {
    val request = form?.focusRequest ?: return@LaunchedEffect
    focusRegistry.scrollAndFocus(request.target)
    currentOnEvent(AddMedicationEvent.FocusHandled)
  }

  PinnedBarScaffold(
    snackbarHostState = snackbarHostState,
    modifier = modifier,
    scrollBehavior = scrollBehavior,
    topBar = {
      val showBack = form?.mode == MedicationFormMode.Add
      FormTopBar(
        title = title,
        scrollBehavior = it,
        navigationIcon = if (showBack) Res.drawable.ic_dose_back else Res.drawable.ic_addmed_close,
        navigationContentDescription = stringResource(
          if (showBack) Res.string.add_medication_back else Res.string.add_medication_close,
        ),
        navigationEnabled = form?.isSaving != true,
        onNavigate = { onEvent(AddMedicationEvent.RequestClose) },
      )
    },
    bottomBar = {
      if (form != null) {
        BottomActionBar(
          label = stringResource(Res.string.add_medication_save),
          enabled = !form.isSaving,
          isWorking = false,
          onPress = { onEvent(AddMedicationEvent.Save) },
        )
      }
    },
  ) { innerPadding ->
    body(innerPadding, context)
  }

  if (form != null) {
    AddMedicationActiveDialogs(
      state = form,
      is24Hour = is24Hour,
      activePicker = activePicker,
      onDismissPicker = { activePicker = null },
      onEvent = onEvent,
    )
  }
}
