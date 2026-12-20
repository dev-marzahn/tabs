package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.marzahn.tabs.ui.common.FormSaveBar
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_back
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.resources.ic_dose_back
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationFormHost(
  title: String,
  form: AddMedicationUiState?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
  body: @Composable (
    innerPadding: PaddingValues,
    focusRegistry: AddMedicationFocusRegistry,
    onOpenPicker: (ActivePicker) -> Unit,
  ) -> Unit,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val focusRegistry = remember { AddMedicationFocusRegistry() }
  val currentOnEvent by rememberUpdatedState(onEvent)
  var activePicker by remember { mutableStateOf<ActivePicker?>(null) }

  LaunchedEffect(form?.focusRequest) {
    val request = form?.focusRequest ?: return@LaunchedEffect
    focusRegistry.scrollAndFocus(request.target)
    currentOnEvent(AddMedicationEvent.FocusHandled)
  }

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      val showBack = form?.mode == MedicationFormMode.Add
      FormTopBar(
        title = title,
        scrollBehavior = scrollBehavior,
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
        FormSaveBar(
          label = stringResource(Res.string.add_medication_save),
          enabled = !form.isSaving,
          onSave = { onEvent(AddMedicationEvent.Save) },
        )
      }
    },
  ) { innerPadding ->
    body(innerPadding, focusRegistry) { activePicker = it }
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
