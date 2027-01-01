package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.Stock

internal abstract class KeptStockFormViewModel<Content : StockFormContent>(
  medicationId: Long,
  savedState: SavedStateHandle,
  store: StockFormStore,
) : StockFormViewModel<Content>(medicationId, savedState, store) {
  protected abstract val stockStoppedNotice: StockNotice

  protected abstract suspend fun firstContent(medication: Medication, stock: Stock): Content

  protected abstract fun Content.following(stock: Stock): Content

  final override suspend fun contentOf(read: KeptStock, shown: Content?) =
    read.stock?.let { stock -> shown?.following(stock) ?: firstContent(read.medication, stock) }

  final override fun leaveWithoutStock() = leave(stockStoppedNotice, StockFormExit.To(stockStoppedNotice.screen))
}
