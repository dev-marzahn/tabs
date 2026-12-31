package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.MinuteTicks
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class LowStocks(
  doses: Doses,
  private val stockRepository: StockRepository,
  private val transactionRunner: TransactionRunner,
  private val minuteTicks: MinuteTicks,
  private val timeZoneProvider: TimeZoneProvider,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
  private val doseSource = doses.source

  fun observe(): Flow<List<LowStock>> =
    combine(
      doseSource.observeChanges(),
      stockRepository.observeChanges(),
      minuteTicks.observe(),
    ) { _, _, _ -> }
      .conflate()
      .map { load() }
      .distinctUntilChanged()
      .flowOn(dispatcher)

  private suspend fun load(): List<LowStock> {
    val (stocksByMedicationId, remainingDosesByMedication) = transactionRunner.runInTransaction {
      stockRepository.getAllByMedicationId() to
        doseSource.loadRemainingDosesByMedication(timeZoneProvider.current())
    }
    return remainingDosesByMedication.mapNotNull { (medication, remainingDoses) ->
      stocksByMedicationId[medication.id]?.let { lowStockOf(medication, it, remainingDoses) }
    }
  }
}
