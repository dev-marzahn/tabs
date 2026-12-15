package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.database.DoseRefColumns
import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

internal class InMemoryMedicationDao : MedicationDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<MedicationEntity>>(emptyList())
  var failObserve: Boolean = false

  override suspend fun insert(entity: MedicationEntity): Long {
    val id = nextId++
    val saved = entity.copy(id = id)
    rows.value = (rows.value + saved).sortedWith(compareBy<MedicationEntity> { it.name.lowercase() }.thenBy { it.id })
    return id
  }

  override suspend fun getById(id: Long): MedicationEntity? = rows.value.firstOrNull { it.id == id }

  override suspend fun getAll(): List<MedicationEntity> = rows.value

  override fun observeAll(): Flow<List<MedicationEntity>> =
    if (failObserve) flow { error("read failure") } else rows
}

internal class InMemoryScheduleDao : ScheduleDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<ScheduleWithTimes>>(emptyList())

  override suspend fun insertSchedule(entity: ScheduleEntity): Long {
    val id = nextId++
    rows.value = rows.value + ScheduleWithTimes(entity.copy(id = id), emptyList())
    return id
  }

  override suspend fun insertTimes(entities: List<ScheduleTimeEntity>) {
    val bySchedule = entities.groupBy { it.scheduleId }
    rows.value = rows.value.map { entry ->
      val added = bySchedule[entry.schedule.id].orEmpty()
      if (added.isEmpty()) entry else entry.copy(times = entry.times + added)
    }
  }

  override suspend fun detachIntakesForSchedule(scheduleId: Long) = Unit

  override suspend fun deleteScheduleRow(id: Long) {
    rows.value = rows.value.filterNot { it.schedule.id == id }
  }

  override suspend fun getById(id: Long): ScheduleWithTimes? = rows.value.firstOrNull { it.schedule.id == id }

  override suspend fun getForMedication(medicationId: Long): List<ScheduleWithTimes> =
    rows.value.filter { it.schedule.medicationId == medicationId }

  override suspend fun getAll(): List<ScheduleWithTimes> = rows.value

  override fun observeAll(): Flow<List<ScheduleWithTimes>> = rows
}

internal class InMemoryIntakeDao : IntakeDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<IntakeEntity>>(emptyList())
  var writeFailure: Exception? = null

  override suspend fun insert(entity: IntakeEntity): Long {
    writeFailure?.let { throw it }
    val id = nextId++
    rows.value = rows.value + entity.copy(id = id)
    return id
  }

  override suspend fun update(entity: IntakeEntity) {
    writeFailure?.let { throw it }
    rows.value = rows.value.map { if (it.id == entity.id) entity else it }
  }

  override suspend fun deleteById(id: Long) {
    writeFailure?.let { throw it }
    rows.value = rows.value.filterNot { it.id == id }
  }

  override suspend fun deleteForDose(scheduleId: Long, scheduledAt: String) {
    writeFailure?.let { throw it }
    rows.value = rows.value.filterNot {
      it.dose?.scheduleId == scheduleId && it.dose?.scheduledAt == scheduledAt
    }
  }

  override suspend fun getById(id: Long): IntakeEntity? = rows.value.firstOrNull { it.id == id }

  override suspend fun getForDose(scheduleId: Long, scheduledAt: String): IntakeEntity? =
    rows.value.firstOrNull { it.dose?.scheduleId == scheduleId && it.dose?.scheduledAt == scheduledAt }

  override suspend fun getForScheduledRange(
    fromDate: String,
    toDateExclusive: String?,
  ): List<IntakeEntity> =
    rows.value.filter { entity ->
      val scheduledAt = entity.dose?.scheduledAt ?: return@filter false
      scheduledAt >= fromDate && (toDateExclusive == null || scheduledAt < toDateExclusive)
    }

  override suspend fun getForMedication(medicationId: Long): List<IntakeEntity> =
    rows.value.filter { it.medicationId == medicationId }.sortedByDescending { it.recordedAtEpochMillis }

  override suspend fun getAll(): List<IntakeEntity> =
    rows.value.sortedByDescending { it.recordedAtEpochMillis }

  override fun observeAll(): Flow<List<IntakeEntity>> = rows

  override suspend fun upsertForDose(entity: IntakeEntity, dose: DoseRefColumns): Long {
    writeFailure?.let { throw it }
    return super.upsertForDose(entity, dose)
  }
}
