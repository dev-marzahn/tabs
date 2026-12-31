package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf

internal fun lowStocksWithoutTicks(
  doses: Doses,
  stocks: StockRepository,
  transactionRunner: TransactionRunner,
  timeZoneProvider: TimeZoneProvider,
  dispatcher: CoroutineDispatcher = Dispatchers.Main,
) = LowStocks(doses, stocks, transactionRunner, { flowOf(Unit) }, timeZoneProvider, dispatcher)
