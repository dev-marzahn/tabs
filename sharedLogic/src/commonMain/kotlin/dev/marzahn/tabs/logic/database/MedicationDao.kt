package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
  @Insert
  suspend fun insert(entity: MedicationEntity): Long

  @Query("SELECT * FROM medications WHERE id = :id")
  suspend fun getById(id: Long): MedicationEntity?

  @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE ASC, id ASC")
  suspend fun getAll(): List<MedicationEntity>

  @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE ASC, id ASC")
  fun observeAll(): Flow<List<MedicationEntity>>
}
