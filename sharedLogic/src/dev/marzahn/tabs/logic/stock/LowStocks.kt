package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.MinuteTicks
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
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

  fun observe(): Flow<List<LowStock>> = observeWatched { all ->
    all.mapNotNull { (medication, watched) -> watched.lowReason?.let { LowStock(medication, it) } }.toList()
  }

  fun observeStockOf(medicationId: Long): Flow<WatchedStock?> = observeWatched { all ->
    all.find { (medication, _) -> medication.id == medicationId }?.second
  }

  private fun <T> observeWatched(select: (Sequence<Pair<Medication, WatchedStock>>) -> T): Flow<T> =
    combine(
      doseSource.observeChanges(),
      stockRepository.observeChanges(),
      minuteTicks.observe(),
    ) { _, _, _ -> }
      .conflate()
      .map { select(loadWatched()) }
      .distinctUntilChanged()
      .flowOn(dispatcher)

  private suspend fun loadWatched(): Sequence<Pair<Medication, WatchedStock>> {
    val (stocksByMedicationId, remainingDosesByMedication) = transactionRunner.runInTransaction {
      stockRepository.getAllByMedicationId() to
        doseSource.loadRemainingDosesByMedication(timeZoneProvider.current())
    }
    return remainingDosesByMedication.asSequence().mapNotNull { (medication, remainingDoses) ->
      stocksByMedicationId[medication.id]?.let { medication to it.watchedFor(medication, remainingDoses) }
    }
  }
}
