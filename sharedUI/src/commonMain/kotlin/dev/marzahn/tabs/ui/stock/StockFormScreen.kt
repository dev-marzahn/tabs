package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.addmedication.DiscardConfirmation
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.FormTopBar
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_close
import dev.marzahn.tabs.ui.resources.add_medication_discard_body
import dev.marzahn.tabs.ui.resources.add_medication_save
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <Content : StockFormContent> StockFormScreen(
  texts: StockFormTexts,
  viewModel: StockFormViewModel<Content>,
  sectionSpacing: Dp,
  onExit: (StockFormExit) -> Unit,
  fields: @Composable ColumnScope.(StockFormUiState.Form<Content>, FocusRequester) -> Unit,
) {
  val errorFocus = remember { FocusRequester() }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val form = state as? StockFormUiState.Form<Content>
  val snackbar = remember { SnackbarHostState() }
  val saveFailed = stringResource(texts.saveFailed)

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = form?.interceptsBack == true,
    onBackCompleted = viewModel::close,
  )
  CollectEffects(viewModel.effects) { effect ->
    when (effect) {
      is StockFormExit -> onExit(effect)
      StockFormEffect.SaveFailed -> launch { snackbar.showSnackbar(saveFailed) }
      StockFormEffect.FocusError -> errorFocus.requestFocus()
    }
  }

  PinnedBarScaffold(
    snackbarHostState = snackbar,
    topBar = {
      val close = stringResource(Res.string.add_medication_close)
      val canClose = form?.isSaving != true
      FormTopBar(stringResource(texts.title), it, close, viewModel::close, navigationEnabled = canClose)
    },
    bottomBar = {
      form?.let {
        val save = stringResource(Res.string.add_medication_save)
        BottomActionBar(save, enabled = !it.isSaving, isWorking = false, viewModel::save)
      }
    },
  ) { innerPadding ->
    when (val current = state) {
      StockFormUiState.Loading -> Unit
      StockFormUiState.Error -> StockReadError(innerPadding)
      is StockFormUiState.Form ->
        FormScrollColumn(innerPadding, sectionSpacing = sectionSpacing) { fields(current, errorFocus) }
    }
  }

  if (form?.isAskingToDiscard == true) {
    DiscardConfirmation(
      title = stringResource(texts.discardTitle),
      body = stringResource(Res.string.add_medication_discard_body),
      onKeepEditing = viewModel::keepEditing,
      onDiscard = viewModel::discard,
    )
  }
}

@Composable
internal fun StockFormMedication(medication: Medication, detail: String? = null) {
  Column {
    Text(medication.displayLabel(), style = MaterialTheme.typography.bodyLarge)
    detail?.let { StockDetail(it) }
  }
}
