package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class MedicationScheduleIds(
  val medicationId: Long,
  val scheduleId: Long,
)

@Dao
interface ScheduleDao {
  @Insert
  suspend fun insertMedication(entity: MedicationEntity): Long

  @Insert
  suspend fun insertSchedule(entity: ScheduleEntity): Long

  @Insert
  suspend fun insertTimes(entities: List<ScheduleTimeEntity>)

  @Transaction
  suspend fun insertMedicationWithSchedule(
    medication: MedicationEntity,
    schedule: ScheduleEntity,
    times: List<ScheduleTimeEntity>,
  ): MedicationScheduleIds {
    val medicationId = insertMedication(medication)
    val scheduleId = insertWithTimes(schedule.copy(medicationId = medicationId), times)
    return MedicationScheduleIds(medicationId = medicationId, scheduleId = scheduleId)
  }

  @Query("UPDATE intakes SET schedule_id = NULL, scheduled_at = NULL WHERE schedule_id = :scheduleId")
  suspend fun detachIntakesForSchedule(scheduleId: Long)

  @Query("DELETE FROM schedules WHERE id = :id")
  suspend fun deleteScheduleRow(id: Long)

  @Transaction
  suspend fun deleteSchedule(id: Long) {
    detachIntakesForSchedule(id)
    deleteScheduleRow(id)
  }

  @Transaction
  suspend fun insertWithTimes(
    entity: ScheduleEntity,
    times: List<ScheduleTimeEntity>,
  ): Long {
    val scheduleId = insertSchedule(entity)
    insertTimes(times.map { it.copy(scheduleId = scheduleId) })
    return scheduleId
  }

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
