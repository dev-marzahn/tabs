package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.RefillEntity
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toColumns
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.model.Amount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

sealed interface StartedStockChangeResult {
  data object StockStopped : StartedStockChangeResult
}

sealed interface StockChangeResult : StartedStockChangeResult {
  data object Saved : StockChangeResult

  data object MedicationGone : StockChangeResult
}

class StockRepository(
  private val medicationDao: MedicationDao,
  private val stockDao: StockDao,
  private val transactionRunner: TransactionRunner,
  private val clock: Clock,
) {
  fun observe(medicationId: Long): Flow<Stock?> =
    stockDao.observeForMedication(medicationId).map { it?.toDomain() }

  fun observeLevelsByMedication(): Flow<Map<Long, StockLevel>> =
    stockDao.observeAll().map { rows -> rows.associate { it.stock.medicationId to it.toDomain().level } }

  fun observeChanges(): Flow<Unit> = stockDao.observeWhetherAny().map { }

  suspend fun getAllByMedicationId(): Map<Long, Stock> =
    stockDao.getAll().associate { it.stock.medicationId to it.toDomain() }

  suspend fun setCount(medicationId: Long, count: StockQuantity): StockChangeResult =
    changeUnlessGone(medicationId) { now ->
      val lowStock = stockDao.getForMedication(medicationId)?.lowStock ?: LowStockSettings().toColumns()
      stockDao.deleteForMedication(medicationId)
      stockDao.insert(
        StockEntity(
          medicationId = medicationId,
          count = count.toDecimalString(),
          countedAtEpochMillis = now,
          lowStock = lowStock,
        ),
      )
      StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  suspend fun setLowStockSettings(medicationId: Long, settings: LowStockSettings): StartedStockChangeResult =
    changeUnlessGone(medicationId) {
      val columns = settings.toColumns()
      val updatedStocks = stockDao.updateLowStock(medicationId, columns.warningPeriodDays, columns.warningCount)
      if (updatedStocks == 0) StartedStockChangeResult.StockStopped else StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  suspend fun stop(medicationId: Long): StockChangeResult =
    changeUnlessGone(medicationId) {
      stockDao.deleteForMedication(medicationId)
      StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  suspend fun addRefill(medicationId: Long, quantity: Amount): StartedStockChangeResult =
    changeUnlessGone(medicationId) { now ->
      val stockId = stockDao.getForMedication(medicationId)?.id
      if (stockId == null) {
        StartedStockChangeResult.StockStopped
      } else {
        stockDao.insertRefill(
          RefillEntity(stockId = stockId, quantity = quantity.toDecimalString(), addedAtEpochMillis = now),
        )
        StockChangeResult.Saved
      }
    } ?: StockChangeResult.MedicationGone

  suspend fun removeRefill(medicationId: Long, refillId: Long): StockChangeResult =
    changeUnlessGone(medicationId) {
      stockDao.deleteRefill(medicationId, refillId)
      StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  private suspend fun <Result : StartedStockChangeResult> changeUnlessGone(
    medicationId: Long,
    change: suspend (nowEpochMillis: Long) -> Result,
  ): Result? =
    transactionRunner.runInTransaction {
      val medication = medicationDao.getById(medicationId)?.toDomain()
      if (medication == null || medication.isArchived) null else change(clock.now().toEpochMilliseconds())
    }
}
