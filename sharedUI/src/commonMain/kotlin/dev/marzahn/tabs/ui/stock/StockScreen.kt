package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.model.formatStockQuantity
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.MedicationConfirmation
import dev.marzahn.tabs.ui.common.ActionRow
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.CollectEffects
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.PinnedBarScaffold
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.common.WarningSurface
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_refill_title
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.resources.ic_stock_stop
import dev.marzahn.tabs.ui.resources.low_stock_warning_title
import dev.marzahn.tabs.ui.resources.stock_card_spoken
import dev.marzahn.tabs.ui.resources.stock_card_with_excess_spoken
import dev.marzahn.tabs.ui.resources.stock_excess_explained
import dev.marzahn.tabs.ui.resources.stock_left_running_low_spoken
import dev.marzahn.tabs.ui.resources.stock_new_count
import dev.marzahn.tabs.ui.resources.stock_read_error
import dev.marzahn.tabs.ui.resources.stock_refill_remove_dialog_confirm
import dev.marzahn.tabs.ui.resources.stock_refill_remove_dialog_title
import dev.marzahn.tabs.ui.resources.stock_refill_remove_failed
import dev.marzahn.tabs.ui.resources.stock_stop
import dev.marzahn.tabs.ui.resources.stock_stop_dialog_body
import dev.marzahn.tabs.ui.resources.stock_stop_dialog_confirm
import dev.marzahn.tabs.ui.resources.stock_stop_dialog_title
import dev.marzahn.tabs.ui.resources.stock_stop_failed
import dev.marzahn.tabs.ui.resources.stock_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockScreen(route: Stock, viewModel: StockViewModel, navigation: StockNavigation) {
  val snackbar = remember { SnackbarHostState() }
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val stopFailed = stringResource(Res.string.stock_stop_failed)
  val removalFailed = stringResource(Res.string.stock_refill_remove_failed)
  CollectEffects(viewModel.effects) { effect ->
    when (effect) {
      StockEffect.StockGone -> navigation.onShowMedication()
      StockEffect.MedicationGone -> navigation.onShowMedications()
      StockEffect.StopFailed -> launch { snackbar.showSnackbar(stopFailed) }
      StockEffect.RemovalFailed -> launch { snackbar.showSnackbar(removalFailed) }
    }
  }
  StockNoticeSnackbarEffect(route, snackbar)

  PinnedBarScaffold(
    snackbarHostState = snackbar,
    topBar = { ScreenTopBar(Res.string.stock_title, navigation.onBack, it) },
    bottomBar = {
      (state as? StockUiState.Content)?.let {
        val addRefill = stringResource(Res.string.add_refill_title)
        BottomActionBar(addRefill, enabled = it.canChange, isWorking = false, navigation.onAddRefill)
      }
    },
  ) { innerPadding ->
    when (val current = state) {
      StockUiState.Loading -> Unit
      StockUiState.Error -> StockReadError(innerPadding)
      is StockUiState.Content -> {
        FormScrollColumn(innerPadding, sectionSpacing = TabsTheme.spacing.extraLarge) {
          StockCard(current, navigation.onEnterNewCount)
          ActionRow(
            label = stringResource(Res.string.low_stock_warning_title),
            subtitle = formatLowStockSettings(current.stock.lowStockSettings, current.medication),
            icon = Res.drawable.ic_notifications_active,
            enabled = current.canChange,
            onClick = navigation.onChangeWarning,
          )
          StockRefills(current, viewModel::askToRemove)
          StopButton(enabled = current.canChange, onClick = viewModel::askToStop)
        }
        StockQuestion(current, onCancel = viewModel::cancel, onConfirm = viewModel::confirm)
      }
    }
  }
}

@Composable
private fun StockQuestion(content: StockUiState.Content, onCancel: () -> Unit, onConfirm: () -> Unit) {
  val words = when (val step = content.step) {
    StockStep.ConfirmingStop -> StockQuestionWords(
      title = stringResource(Res.string.stock_stop_dialog_title),
      body = stringResource(Res.string.stock_stop_dialog_body, content.medication.name),
      confirm = stringResource(Res.string.stock_stop_dialog_confirm),
    )
    is StockStep.ConfirmingRemoval -> StockQuestionWords(
      title = stringResource(Res.string.stock_refill_remove_dialog_title),
      body = formatRefillRemoval(step.added, content),
      confirm = stringResource(Res.string.stock_refill_remove_dialog_confirm),
    )
    StockStep.Idle, StockStep.Changing -> return
  }
  MedicationConfirmation(words.title, words.body, words.confirm, onCancel, onConfirm)
}

private class StockQuestionWords(val title: String, val body: String, val confirm: String)

@Composable
internal fun StockReadError(innerPadding: PaddingValues) {
  FormScrollColumn(innerPadding) {
    StockDetail(stringResource(Res.string.stock_read_error), MaterialTheme.typography.bodyLarge)
  }
}

@Composable
internal fun StockDetail(
  text: String,
  style: TextStyle = MaterialTheme.typography.bodyMedium.tabularFigures(),
  color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  Text(text, color = color, style = style)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StockCard(content: StockUiState.Content, onEnterNewCount: () -> Unit) {
  Column(
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.large),
    modifier = Modifier
      .fillMaxWidth()
      .background(TabsTheme.colors.rowContainer, MaterialTheme.shapes.largeIncreased)
      .padding(TabsTheme.spacing.large),
  ) {
    StockCardText(content)
    FilledTonalButton(
      onClick = onEnterNewCount,
      enabled = content.canChange,
      colors = with(MaterialTheme.colorScheme) {
        ButtonDefaults.filledTonalButtonColors(primaryContainer, onPrimaryContainer)
      },
    ) {
      Text(stringResource(Res.string.stock_new_count))
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StockCardText(content: StockUiState.Content) {
  val (medication, stock, countedAt) = content
  val lowReason = content.lowReason
  val unit = medication.unit
  val is24Hour = rememberIs24HourFormat()
  val excessExplained = (stock.level as? StockLevel.TakenBeyondCount)?.let { level ->
    stringResource(Res.string.stock_excess_explained, formatStockQuantity(level.excess, unit))
  }
  val label = medication.displayLabel()
  val quantityLeft = formatStockLeft(stock.level, unit, StockWording.Spoken)
  val left = lowReason
    ?.let { formatRunningLow(it, unit, LowStockWording.Spoken) }
    ?.let { stringResource(Res.string.stock_left_running_low_spoken, quantityLeft, it) }
    ?: quantityLeft
  val counted = formatCounted(stock.count, unit, countedAt, is24Hour, StockWording.Spoken)
  val spoken = excessExplained
    ?.let { stringResource(Res.string.stock_card_with_excess_spoken, label, left, counted, it) }
    ?: stringResource(Res.string.stock_card_spoken, label, left, counted)
  Column(
    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.extraSmall),
  ) {
    Text(label, style = MaterialTheme.typography.bodyLarge)
    Text(
      text = formatStockLeft(stock.level, unit),
      style = MaterialTheme.typography.headlineMediumEmphasized.tabularFigures(),
    )
    lowReason?.let { RunningLowStrip(formatRunningLow(it, unit, LowStockWording.Shown)) }
    excessExplained?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    StockDetail(formatCounted(stock.count, unit, countedAt, is24Hour))
  }
}

@Composable
private fun RunningLowStrip(text: String) {
  WarningSurface(
    shape = MaterialTheme.shapes.medium,
    contentPadding = PaddingValues(TabsTheme.spacing.medium),
    iconSpacing = TabsTheme.spacing.small,
    modifier = Modifier.padding(vertical = TabsTheme.spacing.extraSmall),
  ) {
    Text(text, style = MaterialTheme.typography.bodyMedium.tabularFigures())
  }
}

@Composable
private fun StopButton(enabled: Boolean, onClick: () -> Unit) {
  TextButton(onClick, enabled = enabled) {
    Icon(painterResource(Res.drawable.ic_stock_stop), null, Modifier.size(TabsTheme.sizes.buttonIcon))
    Spacer(Modifier.width(TabsTheme.spacing.small))
    Text(stringResource(Res.string.stock_stop))
  }
}
