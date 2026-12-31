package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StockDao {
  @Insert
  suspend fun insert(entity: StockEntity): Long

  @Query("DELETE FROM stocks WHERE medication_id = :medicationId")
  suspend fun deleteForMedication(medicationId: Long)

  @Transaction
  @Query("SELECT * FROM stocks WHERE medication_id = :medicationId")
  fun observeForMedication(medicationId: Long): Flow<StockWithChanges?>

  @Transaction
  @Query("SELECT * FROM stocks")
  fun observeAll(): Flow<List<StockWithChanges>>

  @Transaction
  @Query("SELECT * FROM stocks")
  suspend fun getAll(): List<StockWithChanges>

  @Query("SELECT EXISTS (SELECT 1 FROM stocks) OR EXISTS (SELECT 1 FROM refills)")
  fun observeWhetherAny(): Flow<Boolean>

  @Query("SELECT * FROM stocks WHERE medication_id = :medicationId")
  suspend fun getForMedication(medicationId: Long): StockEntity?

  @Query(
    """
    UPDATE stocks
    SET warning_period_days = :warningPeriodDays, warning_count = :warningCount
    WHERE medication_id = :medicationId
    """,
  )
  suspend fun updateLowStock(medicationId: Long, warningPeriodDays: Int, warningCount: String?): Int

  @Insert
  suspend fun insertRefill(entity: RefillEntity): Long

  @Query(
    """
    DELETE FROM refills
    WHERE id = :refillId
      AND stock_id = (SELECT id FROM stocks WHERE medication_id = :medicationId)
    """,
  )
  suspend fun deleteRefill(medicationId: Long, refillId: Long)
}
