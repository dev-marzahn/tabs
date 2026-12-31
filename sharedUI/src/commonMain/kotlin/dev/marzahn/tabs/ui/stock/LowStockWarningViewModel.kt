package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.amountInputModeFor
import dev.marzahn.tabs.ui.addmedication.amountToInputFields
import dev.marzahn.tabs.ui.navigation.LowStockWarning

private const val DAYS_KEY = "typed-days"

internal data class LowStockWarningContent(
  val level: StockLevel,
  val savedCount: Amount?,
  val initialDaysText: String,
  override val initialQuantity: TypedQuantity,
  val daysText: String,
) : StockFormContent {
  override val isChanged: Boolean get() = daysText != initialDaysText
}

internal class LowStockWarningViewModel(
  private val route: LowStockWarning,
  savedState: SavedStateHandle,
  private val store: StockFormStore,
) : KeptStockFormViewModel<LowStockWarningContent>(route.medicationId, savedState, store) {
  override val stockStoppedNotice = StockNotice.LowStockWarningNotChanged(route.medicationId)

  init {
    follow()
  }

  fun onDaysChange(text: String) = edit(StockFormField.Days) {
    savedState[DAYS_KEY] = text
    it.copy(content = it.content.copy(daysText = text))
  }

  override fun submissionOf(form: StockFormUiState.Form<LowStockWarningContent>): StockSubmission {
    val days = parseWarningPeriod(form.content.daysText)
    val isCountUntouched = form.typed == form.content.initialQuantity
    val count = if (isCountUntouched) form.content.savedCount else form.typedAmount
    val errors = buildSet {
      if (days == null) add(StockFormField.Days)
      if (count == null && !form.typed.isBlank) add(StockFormField.Quantity)
    }
    if (days == null || errors.isNotEmpty()) return StockSubmission.Refused(errors)
    return StockSubmission.Write(StockNotice.LowStockWarningSaved(route.medicationId)) {
      store.stocks.setLowStockSettings(route.medicationId, LowStockSettings(days, count))
    }
  }

  override fun LowStockWarningContent.following(stock: Stock) = copy(level = stock.level)

  override suspend fun firstContent(medication: Medication, stock: Stock): LowStockWarningContent {
    val (warningPeriodDays, warningCount) = stock.lowStockSettings
    val initialDaysText = warningPeriodDays.toString()
    val initialQuantity = warningCount
      ?.let { amountToInputFields(it, amountInputModeFor(medication.form)) }
      ?.let { (text, fraction) -> TypedQuantity(text, fraction) }
      ?: TypedQuantity()
    return LowStockWarningContent(
      level = stock.level,
      savedCount = warningCount,
      initialDaysText = initialDaysText,
      initialQuantity = initialQuantity,
      daysText = savedState[DAYS_KEY] ?: initialDaysText,
    )
  }
}

private fun parseWarningPeriod(text: String): Int? =
  text.takeIf { typed -> typed.all { it in '0'..'9' } }
    ?.toIntOrNull()
    ?.takeIf { it in LowStockSettings.allowedWarningPeriodDays }
