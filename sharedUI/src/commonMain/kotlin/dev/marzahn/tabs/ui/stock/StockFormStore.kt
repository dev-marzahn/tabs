package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.stock.StockRepository

internal class StockFormStore(
  val stocks: StockRepository,
  val reader: MedicationStockReader,
  val notices: StockNoticeHolder,
)
