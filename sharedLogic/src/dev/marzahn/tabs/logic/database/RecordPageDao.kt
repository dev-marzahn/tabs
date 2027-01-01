package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface RecordPageDao {
  @Query("SELECT * FROM medications WHERE id > :id ORDER BY id LIMIT 500")
  suspend fun medicationsAfter(id: Long): List<MedicationEntity>

  @Transaction
  @Query("SELECT * FROM schedules WHERE id > :id ORDER BY id LIMIT 500")
  suspend fun schedulesAfter(id: Long): List<ScheduleWithTimes>

  @Query("SELECT * FROM intakes WHERE id > :id ORDER BY id LIMIT 500")
  suspend fun intakesAfter(id: Long): List<IntakeEntity>

  @Query("SELECT * FROM stocks WHERE id > :id ORDER BY id LIMIT 500")
  suspend fun stocksAfter(id: Long): List<StockEntity>

  @Query("SELECT * FROM refills WHERE id > :id ORDER BY id LIMIT 500")
  suspend fun refillsAfter(id: Long): List<RefillEntity>
}
