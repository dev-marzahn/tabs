package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.RefillEntity
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.model.Amount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

sealed interface AddRefillResult {
  data object StockStopped : AddRefillResult
}

sealed interface StockChangeResult : AddRefillResult {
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

  suspend fun setCount(medicationId: Long, count: StockQuantity): StockChangeResult =
    changeUnlessGone(medicationId) { now ->
      stockDao.deleteForMedication(medicationId)
      stockDao.insert(
        StockEntity(medicationId = medicationId, count = count.toDecimalString(), countedAtEpochMillis = now),
      )
      StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  suspend fun stop(medicationId: Long): StockChangeResult =
    changeUnlessGone(medicationId) {
      stockDao.deleteForMedication(medicationId)
      StockChangeResult.Saved
    } ?: StockChangeResult.MedicationGone

  suspend fun addRefill(medicationId: Long, quantity: Amount): AddRefillResult =
    changeUnlessGone(medicationId) { now ->
      val stockId = stockDao.getIdForMedication(medicationId)
      if (stockId == null) {
        AddRefillResult.StockStopped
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

  private suspend fun <Result : AddRefillResult> changeUnlessGone(
    medicationId: Long,
    change: suspend (nowEpochMillis: Long) -> Result,
  ): Result? =
    transactionRunner.runInTransaction {
      val medication = medicationDao.getById(medicationId)?.toDomain()
      if (medication == null || medication.isArchived) null else change(clock.now().toEpochMilliseconds())
    }
}
