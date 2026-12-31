package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity

internal data class StockCountContent(val currentLevel: StockLevel?) : StockFormContent

internal class StockCountViewModel(
  private val medicationId: Long,
  savedState: SavedStateHandle,
  private val store: StockFormStore,
) : StockFormViewModel<StockCountContent>(medicationId, savedState, store) {
  init {
    follow()
  }

  override suspend fun contentOf(read: KeptStock, shown: StockCountContent?) =
    StockCountContent(read.stock?.level)

  override fun submissionOf(form: StockFormUiState.Form<StockCountContent>): StockSubmission {
    val count = parseStockCount(form.typed.text, form.typed.fraction, form.amountInputMode) ?: return QuantityRefused
    val level = if (count == StockQuantity.ZERO) StockLevel.NoneLeft else StockLevel.Left(count)
    val set = StockNotice.Changed(medicationId, StockChange.CountSet, level, form.medication.unit)
    return StockSubmission.Write(set) { store.stocks.setCount(medicationId, count) }
  }
}
