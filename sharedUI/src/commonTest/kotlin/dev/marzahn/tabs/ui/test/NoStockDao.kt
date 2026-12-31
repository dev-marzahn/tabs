package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.RefillEntity
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.StockWithChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal object NoStockDao : StockDao {
  override suspend fun insert(entity: StockEntity): Long = error("No Stock is kept here")
  override suspend fun deleteForMedication(medicationId: Long) = Unit
  override fun observeForMedication(medicationId: Long): Flow<StockWithChanges?> = flowOf(null)
  override fun observeAll(): Flow<List<StockWithChanges>> = flowOf(emptyList())
  override suspend fun getAll(): List<StockWithChanges> = emptyList()
  override fun observeWhetherAny(): Flow<Boolean> = flowOf(false)
  override suspend fun getForMedication(medicationId: Long): StockEntity? = null
  override suspend fun updateLowStock(medicationId: Long, warningPeriodDays: Int, warningCount: String?): Int = 0
  override suspend fun insertRefill(entity: RefillEntity): Long = error("No Stock is kept here")
  override suspend fun deleteRefill(medicationId: Long, refillId: Long) = Unit
}
