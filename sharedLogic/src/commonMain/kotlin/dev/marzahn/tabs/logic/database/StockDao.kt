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

  @Query("SELECT id FROM stocks WHERE medication_id = :medicationId")
  suspend fun getIdForMedication(medicationId: Long): Long?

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
