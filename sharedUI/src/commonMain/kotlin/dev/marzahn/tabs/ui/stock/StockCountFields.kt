package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FormCard
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.RetainedLaunchedEffect
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_count_error
import dev.marzahn.tabs.ui.resources.stock_count_help
import dev.marzahn.tabs.ui.resources.stock_count_label
import dev.marzahn.tabs.ui.resources.stock_count_label_spoken
import dev.marzahn.tabs.ui.resources.stock_level_in_tabs
import dev.marzahn.tabs.ui.resources.stock_level_with_excess
import dev.marzahn.tabs.ui.resources.stock_new_count_info
import dev.marzahn.tabs.ui.resources.stock_set_info
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val CountTexts = QuantityTexts(
  label = Res.string.stock_count_label,
  spokenLabel = Res.string.stock_count_label_spoken,
  help = Res.string.stock_count_help,
  error = Res.string.stock_count_error,
)

@Composable
internal fun ColumnScope.StockCountFields(
  form: StockFormUiState.Form<StockCountContent>,
  errorFocus: FocusRequester,
  onTypedChange: (TypedQuantityChange) -> Unit,
) {
  val level = form.content.currentLevel
  RetainedLaunchedEffect(Unit) { errorFocus.requestFocus() }
  StockFormMedication(form.medication, detail = level?.let { formatLevelInTabs(it, form.medication.unit) })
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium)) {
    FormCard { QuantityInput(CountTexts, form, errorFocus, onTypedChange) }
    FormInfoCard(
      heading = null,
      text = stringResource(if (level == null) Res.string.stock_set_info else Res.string.stock_new_count_info),
    )
  }
}

@Composable
private fun formatLevelInTabs(level: StockLevel, unit: String): String {
  val inTabs = stringResource(Res.string.stock_level_in_tabs, formatStockLeft(level, unit))
  if (level !is StockLevel.TakenBeyondCount) return inTabs
  return stringResource(Res.string.stock_level_with_excess, inTabs, formatStockExcess(level, unit))
}
