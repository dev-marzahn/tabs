package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.coroutines.flow.Flow

data class MedicationWithSchedules(
  @Embedded val medication: MedicationEntity,
  @Relation(parentColumn = "id", entityColumn = "medication_id", entity = ScheduleEntity::class)
  val schedules: List<ScheduleWithTimes>,
)

@Dao
interface MedicationDao {
  @Transaction
  @Query("SELECT * FROM medications")
  fun observeWithSchedules(): Flow<List<MedicationWithSchedules>>

  @Insert
  suspend fun insert(entity: MedicationEntity): Long

  @Query(
    """
    UPDATE medications
    SET name = :name, strength = :strength, form = :form, unit = :unit
    WHERE id = :id
    """,
  )
  suspend fun updateDetails(
    id: Long,
    name: String,
    strength: String?,
    form: MedicationForm,
    unit: String,
  )

  @Query("UPDATE medications SET archived_at_epoch_millis = :archivedAtEpochMillis WHERE id = :id")
  suspend fun updateArchivedAt(id: Long, archivedAtEpochMillis: Long?)

  @Query("DELETE FROM medications WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("SELECT * FROM medications WHERE id = :id")
  suspend fun getById(id: Long): MedicationEntity?

  @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE ASC, id ASC")
  suspend fun getAll(): List<MedicationEntity>

  @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE ASC, id ASC")
  fun observeAll(): Flow<List<MedicationEntity>>

  @Query("SELECT * FROM medications WHERE archived_at_epoch_millis IS NULL ORDER BY name COLLATE NOCASE ASC, id ASC")
  fun observeActive(): Flow<List<MedicationEntity>>

  @Query(
    """
    SELECT * FROM medications
    WHERE archived_at_epoch_millis IS NOT NULL
    ORDER BY archived_at_epoch_millis DESC, name COLLATE NOCASE ASC, id ASC
    """,
  )
  fun observeArchived(): Flow<List<MedicationEntity>>
}

internal suspend fun MedicationDao.requireMedication(id: Long): Medication =
  requireNotNull(getById(id)) { "Medication $id not found" }.toDomain()
