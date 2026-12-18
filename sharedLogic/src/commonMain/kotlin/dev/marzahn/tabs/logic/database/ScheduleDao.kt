package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
  @Insert
  suspend fun insertSchedule(entity: ScheduleEntity): Long

  @Insert
  suspend fun insertTimes(entities: List<ScheduleTimeEntity>)

  @Transaction
  suspend fun insertWithTimes(
    entity: ScheduleEntity,
    times: List<ScheduleTimeEntity>,
  ): Long {
    val scheduleId = insertSchedule(entity)
    insertTimes(times.map { it.copy(scheduleId = scheduleId) })
    return scheduleId
  }

  @Query(
    """
    UPDATE schedules
    SET effective_until_epoch_millis = :effectiveUntilEpochMillis, closed_by_archive = 0
    WHERE id = :scheduleId
    """,
  )
  suspend fun closeScheduleForEdit(scheduleId: Long, effectiveUntilEpochMillis: Long)

  @Query(
    """
    UPDATE schedules
    SET effective_until_epoch_millis = :effectiveUntilEpochMillis, closed_by_archive = 1
    WHERE medication_id = :medicationId AND effective_until_epoch_millis IS NULL
    """,
  )
  suspend fun closeActiveForArchive(medicationId: Long, effectiveUntilEpochMillis: Long)

  @Transaction
  suspend fun replaceSchedule(
    oldScheduleId: Long,
    effectiveUntilEpochMillis: Long,
    newSchedule: ScheduleEntity,
    newTimes: List<ScheduleTimeEntity>,
  ): Long {
    closeScheduleForEdit(oldScheduleId, effectiveUntilEpochMillis)
    return insertWithTimes(newSchedule, newTimes)
  }

  @Query("UPDATE schedules SET retained_unit = :unit WHERE medication_id = :medicationId AND retained_unit IS NULL")
  suspend fun retainUnit(medicationId: Long, unit: String)

  @Query("DELETE FROM schedules WHERE medication_id = :medicationId")
  suspend fun deleteForMedication(medicationId: Long)

  @Transaction
  @Query(
    """
    SELECT * FROM schedules
    WHERE medication_id = :medicationId AND effective_until_epoch_millis IS NULL
    ORDER BY id DESC LIMIT 1
    """,
  )
  suspend fun getActiveForMedication(medicationId: Long): ScheduleWithTimes?

  @Transaction
  @Query(
    """
    SELECT * FROM schedules
    WHERE medication_id = :medicationId AND closed_by_archive = 1
    ORDER BY id DESC LIMIT 1
    """,
  )
  suspend fun getLastArchivedForMedication(medicationId: Long): ScheduleWithTimes?

  @Transaction
  @Query("SELECT * FROM schedules WHERE id = :id")
  suspend fun getById(id: Long): ScheduleWithTimes?

  @Transaction
  @Query("SELECT * FROM schedules WHERE medication_id = :medicationId ORDER BY id ASC")
  suspend fun getForMedication(medicationId: Long): List<ScheduleWithTimes>

  @Transaction
  @Query("SELECT * FROM schedules ORDER BY id ASC")
  suspend fun getAll(): List<ScheduleWithTimes>

  @Transaction
  @Query("SELECT * FROM schedules ORDER BY id ASC")
  fun observeAll(): Flow<List<ScheduleWithTimes>>
}
