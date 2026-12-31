package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository

internal data class StockCountContent(val currentLevel: StockLevel?) : StockFormContent

internal class StockCountViewModel(
  private val medicationId: Long,
  private val stockRepository: StockRepository,
  savedState: SavedStateHandle,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : StockFormViewModel<StockCountContent>(medicationId, savedState, medicationStockReader, noticeHolder) {
  init {
    follow(failed = StockFormUiState.Error)
  }

  override suspend fun contentOf(read: MedicationStock.Kept, shown: StockCountContent?) =
    StockCountContent(read.stock?.level)

  override fun submissionOf(form: StockFormUiState.Form<StockCountContent>): StockSubmission? {
    val count = parseStockCount(form.typed.text, form.typed.fraction, form.amountInputMode) ?: return null
    val level = if (count == StockQuantity.ZERO) StockLevel.NoneLeft else StockLevel.Left(count)
    val set = StockNotice.Changed(medicationId, StockChange.CountSet, level, form.medication.unit)
    return StockSubmission(set) { stockRepository.setCount(medicationId, count) }
  }
}
