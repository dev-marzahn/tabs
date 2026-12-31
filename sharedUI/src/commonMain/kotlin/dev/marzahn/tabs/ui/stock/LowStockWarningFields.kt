package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.FormInfoCard
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.low_stock_warning_count_error
import dev.marzahn.tabs.ui.resources.low_stock_warning_count_help
import dev.marzahn.tabs.ui.resources.low_stock_warning_count_label
import dev.marzahn.tabs.ui.resources.low_stock_warning_count_label_spoken
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_error
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_help
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_label
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_unit
import dev.marzahn.tabs.ui.resources.low_stock_warning_info
import dev.marzahn.tabs.ui.resources.low_stock_warning_info_as_needed
import org.jetbrains.compose.resources.stringResource

private val WarningCountTexts = QuantityTexts(
  label = Res.string.low_stock_warning_count_label,
  spokenLabel = Res.string.low_stock_warning_count_label_spoken,
  help = Res.string.low_stock_warning_count_help,
  error = Res.string.low_stock_warning_count_error,
)

@Composable
internal fun ColumnScope.LowStockWarningFields(
  form: StockFormUiState.Form<LowStockWarningContent>,
  errorFocus: StockFormFocus,
  onDaysChange: (String) -> Unit,
  onTypedChange: (TypedQuantityChange) -> Unit,
) {
  val medication = form.medication
  StockFormMedication(medication, detail = formatStockLeft(form.content.level, medication.unit))
  if (!medication.isAsNeeded) WarningPeriodInput(form, errorFocus[StockFormField.Days], onDaysChange)
  QuantityInput(WarningCountTexts, form, errorFocus[StockFormField.Quantity], onTypedChange)
  FormInfoCard(
    heading = null,
    text = stringResource(
      if (medication.isAsNeeded) Res.string.low_stock_warning_info_as_needed else Res.string.low_stock_warning_info,
    ),
  )
}

@Composable
private fun WarningPeriodInput(
  form: StockFormUiState.Form<LowStockWarningContent>,
  focus: FocusRequester,
  onDaysChange: (String) -> Unit,
) {
  val label = stringResource(Res.string.low_stock_warning_days_label)
  val allowed = LowStockSettings.allowedWarningPeriodDays
  StockNumberField(
    words = StockNumberWords(
      label = label,
      spokenLabel = label,
      unit = stringResource(Res.string.low_stock_warning_days_unit),
      help = stringResource(Res.string.low_stock_warning_days_help),
      error = stringResource(Res.string.low_stock_warning_days_error, allowed.first, allowed.last),
    ),
    text = form.content.daysText,
    inputMode = AmountInputMode.Whole,
    isError = StockFormField.Days in form.errors,
    focus = focus,
    onTextChange = onDaysChange,
  )
}
