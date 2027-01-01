package dev.marzahn.tabs.logic.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import dev.marzahn.tabs.logic.stock.countedAgainstStock
import kotlinx.coroutines.flow.Flow

@Dao
interface IntakeDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(entity: IntakeEntity): Long

  @Update
  suspend fun update(entity: IntakeEntity)

  @Transaction
  suspend fun upsertForDose(entity: IntakeEntity, dose: DoseRefColumns): Long {
    val existing = getForDose(dose.scheduleId, dose.scheduledAt)
    val toSave = countedAgainstStock(entity.copy(id = existing?.id ?: 0, dose = dose), previous = existing)
    return if (existing != null) {
      update(toSave)
      existing.id
    } else {
      insert(toSave)
    }
  }

  @Transaction
  suspend fun upsertAllForDose(entries: List<Pair<IntakeEntity, DoseRefColumns>>): List<Long> =
    entries.map { (entity, dose) -> upsertForDose(entity, dose) }

  @Query("SELECT * FROM stocks WHERE medication_id = :medicationId")
  suspend fun getStock(medicationId: Long): StockEntity?

  @Query("DELETE FROM intakes WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM intakes WHERE schedule_id = :scheduleId AND scheduled_at = :scheduledAt")
  suspend fun deleteForDose(scheduleId: Long, scheduledAt: String)

  @Query("SELECT * FROM intakes WHERE id = :id")
  suspend fun getById(id: Long): IntakeEntity?

  @Query("SELECT * FROM intakes WHERE schedule_id = :scheduleId AND scheduled_at = :scheduledAt LIMIT 1")
  suspend fun getForDose(scheduleId: Long, scheduledAt: String): IntakeEntity?

  @Query(
    """
    SELECT * FROM intakes
    WHERE scheduled_at >= :fromDate
      AND (:toDateExclusive IS NULL OR scheduled_at < :toDateExclusive)
    """,
  )
  suspend fun getForScheduledRange(
    fromDate: String,
    toDateExclusive: String? = null,
  ): List<IntakeEntity>

  @Query("SELECT COUNT(*) FROM intakes WHERE medication_id = :medicationId")
  suspend fun countForMedication(medicationId: Long): Int

  @Query(
    """
    SELECT * FROM intakes
    WHERE schedule_id IS NULL
      AND scheduled_at IS NULL
      AND recorded_at_epoch_millis >= :fromEpochMillis
      AND recorded_at_epoch_millis < :toEpochMillisExclusive
    ORDER BY recorded_at_epoch_millis ASC, id ASC
    """,
  )
  suspend fun getUnscheduledInRange(
    fromEpochMillis: Long,
    toEpochMillisExclusive: Long,
  ): List<IntakeEntity>

  @Query("SELECT * FROM intakes ORDER BY recorded_at_epoch_millis DESC")
  suspend fun getAll(): List<IntakeEntity>

  @Query("SELECT MIN(scheduled_at) FROM intakes")
  suspend fun getEarliestScheduledAt(): String?

  @Query(
    """
    SELECT MIN(recorded_at_epoch_millis) FROM intakes
    WHERE schedule_id IS NULL
      AND scheduled_at IS NULL
    """,
  )
  suspend fun getEarliestUnscheduledEpochMillis(): Long?

  @Query("SELECT EXISTS (SELECT 1 FROM intakes)")
  fun observeWhetherAny(): Flow<Boolean>
}
