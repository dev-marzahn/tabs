package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.AmountField
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.DiscardConfirmation
import dev.marzahn.tabs.ui.addmedication.FormInfoCard
import dev.marzahn.tabs.ui.addmedication.FractionChips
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
import dev.marzahn.tabs.ui.resources.stock_count_discard_title
import dev.marzahn.tabs.ui.resources.stock_count_error
import dev.marzahn.tabs.ui.resources.stock_count_help
import dev.marzahn.tabs.ui.resources.stock_count_label
import dev.marzahn.tabs.ui.resources.stock_count_label_spoken
import dev.marzahn.tabs.ui.resources.stock_count_save_failed
import dev.marzahn.tabs.ui.resources.stock_level_in_tabs
import dev.marzahn.tabs.ui.resources.stock_level_with_excess
import dev.marzahn.tabs.ui.resources.stock_new_count_info
import dev.marzahn.tabs.ui.resources.stock_set_info
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val CountUnitMaxWidth = 160.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockCountScreen(
  title: StringResource,
  viewModel: StockCountViewModel,
  onClose: () -> Unit,
  onShowStock: () -> Unit,
  onShowMedications: () -> Unit,
) {
  val countFocus = remember { FocusRequester() }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val form = state as? StockCountUiState.Form
  val snackbar = remember { SnackbarHostState() }
  val saveFailed = stringResource(Res.string.stock_count_save_failed)

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = form?.interceptsBack == true,
    onBackCompleted = viewModel::close,
  )
  CollectEffects(viewModel.effects) { effect ->
    when (effect) {
      StockCountEffect.Saved -> onShowStock()
      StockCountEffect.Closed -> onClose()
      StockCountEffect.MedicationGone -> onShowMedications()
      StockCountEffect.SaveFailed -> launch { snackbar.showSnackbar(saveFailed) }
      StockCountEffect.FocusCount -> countFocus.requestFocus()
    }
  }

  PinnedBarScaffold(
    snackbarHostState = snackbar,
    topBar = {
      val close = stringResource(Res.string.add_medication_close)
      val canClose = form?.isSaving != true
      FormTopBar(stringResource(title), it, close, viewModel::close, navigationEnabled = canClose)
    },
    bottomBar = {
      form?.let {
        val save = stringResource(Res.string.add_medication_save)
        BottomActionBar(save, enabled = !it.isSaving, isWorking = false, viewModel::save)
      }
    },
  ) { innerPadding ->
    when (val current = state) {
      StockCountUiState.Loading -> Unit
      StockCountUiState.Error -> StockReadError(innerPadding)
      is StockCountUiState.Form ->
        StockCountForm(current, countFocus, innerPadding, viewModel::onFractionToggle, viewModel::onTextChange)
    }
  }

  if (form?.isAskingToDiscard == true) {
    DiscardConfirmation(
      title = stringResource(Res.string.stock_count_discard_title),
      body = stringResource(Res.string.add_medication_discard_body),
      onKeepEditing = viewModel::keepEditing,
      onDiscard = viewModel::discard,
    )
  }
}

@Composable
private fun StockCountForm(
  form: StockCountUiState.Form,
  countFocus: FocusRequester,
  innerPadding: PaddingValues,
  onFractionToggle: (AmountFraction) -> Unit,
  onTextChange: (String) -> Unit,
) {
  SideEffect(countFocus) { countFocus.requestFocus() }

  FormScrollColumn(innerPadding, sectionSpacing = TabsTheme.spacing.large) {
    CountedMedication(form)
    Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
      CountField(form, onTextChange, Modifier.focusRequester(countFocus))
      if (form.amountInputMode == AmountInputMode.Fractional) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
          FractionChips(form.entry.fraction, onFractionToggle)
        }
      }
    }
    FormInfoCard(
      heading = null,
      text = stringResource(
        if (form.currentLevel == null) Res.string.stock_set_info else Res.string.stock_new_count_info,
      ),
    )
  }
}

@Composable
private fun CountedMedication(form: StockCountUiState.Form) {
  Column {
    Text(form.medication.displayLabel(), style = MaterialTheme.typography.bodyLarge)
    if (form.currentLevel != null) StockDetail(formatLevelInTabs(form.currentLevel, form.medication.unit))
  }
}

@Composable
private fun formatLevelInTabs(level: StockLevel, unit: String): String {
  val inTabs = stringResource(Res.string.stock_level_in_tabs, formatStockLeft(level, unit))
  if (level !is StockLevel.TakenBeyondCount) return inTabs
  return stringResource(Res.string.stock_level_with_excess, inTabs, formatStockExcess(level, unit))
}

@Composable
private fun CountField(
  form: StockCountUiState.Form,
  onTextChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val unit = formatUnitWithoutNumber(form.medication.unit)
  val errorText = stringResource(Res.string.stock_count_error)
  AmountField(
    text = form.entry.text,
    onAmountChange = onTextChange,
    amountInputMode = form.amountInputMode,
    isError = form.hasError,
    label = stringResource(Res.string.stock_count_label),
    spokenLabel = stringResource(Res.string.stock_count_label_spoken, unit),
    unit = unit,
    unitMaxWidth = CountUnitMaxWidth,
    supportingText = {
      if (form.hasError) {
        Text(errorText, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
      } else {
        Text(stringResource(Res.string.stock_count_help))
      }
    },
    modifier = modifier
      .fillMaxWidth()
      .semantics { if (form.hasError) error(errorText) },
  )
}
