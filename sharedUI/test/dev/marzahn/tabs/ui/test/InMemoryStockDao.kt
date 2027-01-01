package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.LowStockColumns
import dev.marzahn.tabs.logic.database.RefillEntity
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.StockWithChanges
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

internal class InMemoryStockDao : StockDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<StockWithChanges>>(emptyList())
  var writeFailure: Exception? = null
  var readFailure: Exception? = null
  var deleteDuration = Duration.ZERO

  fun recordTaken(medicationId: Long, amount: String) = change(medicationId) {
    it.copy(takenAmounts = it.takenAmounts + amount)
  }

  override suspend fun insert(entity: StockEntity): Long {
    writeFailure?.let { throw it }
    val id = nextId++
    rows.update { it + StockWithChanges(entity.copy(id = id), refills = emptyList(), takenAmounts = emptyList()) }
    return id
  }

  override suspend fun deleteForMedication(medicationId: Long) {
    delay(deleteDuration)
    writeFailure?.let { throw it }
    rows.update { all -> all.filterNot { it.stock.medicationId == medicationId } }
  }

  override fun observeForMedication(medicationId: Long): Flow<StockWithChanges?> =
    observeAll().map { all -> all.firstOrNull { it.stock.medicationId == medicationId } }

  override fun observeAll(): Flow<List<StockWithChanges>> = rows.map { all ->
    readFailure?.let { throw it }
    all
  }

  override suspend fun getAll(): List<StockWithChanges> = observeAll().first()

  override fun observeWhetherAny(): Flow<Boolean> = observeAll().map { it.isNotEmpty() }

  override suspend fun getForMedication(medicationId: Long): StockEntity? =
    rows.value.firstOrNull { it.stock.medicationId == medicationId }?.stock

  override suspend fun updateLowStock(medicationId: Long, warningPeriodDays: Int, warningCount: String?): Int {
    writeFailure?.let { throw it }
    change(medicationId) {
      it.copy(stock = it.stock.copy(lowStock = LowStockColumns(warningPeriodDays, warningCount)))
    }
    return rows.value.count { it.stock.medicationId == medicationId }
  }

  override suspend fun insertRefill(entity: RefillEntity): Long {
    writeFailure?.let { throw it }
    val id = nextId++
    rows.update { all ->
      all.map { if (it.stock.id == entity.stockId) it.copy(refills = it.refills + entity.copy(id = id)) else it }
    }
    return id
  }

  override suspend fun deleteRefill(medicationId: Long, refillId: Long) {
    delay(deleteDuration)
    writeFailure?.let { throw it }
    change(medicationId) { it.copy(refills = it.refills.filterNot { refill -> refill.id == refillId }) }
  }

  private fun change(medicationId: Long, transform: (StockWithChanges) -> StockWithChanges) =
    rows.update { all -> all.map { if (it.stock.medicationId == medicationId) transform(it) else it } }
}
