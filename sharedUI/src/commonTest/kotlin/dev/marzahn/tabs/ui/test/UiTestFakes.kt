package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.DoseRefColumns
import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.MedicationScheduleIds
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Instant

internal class FakeClock(var now: Instant) : Clock {
  override fun now(): Instant = now
}

internal class FakeReminderScheduler : ReminderScheduler {
  override val exactAlarmsAllowed: Boolean = true
  var rescheduleCalls: Int = 0
  var rescheduleFailure: Exception? = null

  override suspend fun reschedule() {
    rescheduleCalls++
    rescheduleFailure?.let { throw it }
  }
}

internal class InMemoryMedicationDao : MedicationDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<MedicationEntity>>(emptyList())
  var failObserve: Boolean = false
  var insertFailure: Exception? = null

  internal fun snapshot(): Pair<Long, List<MedicationEntity>> = nextId to rows.value

  internal fun restore(snapshot: Pair<Long, List<MedicationEntity>>) {
    nextId = snapshot.first
    rows.value = snapshot.second
  }

  override suspend fun insert(entity: MedicationEntity): Long {
    insertFailure?.let { throw it }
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

internal class InMemoryScheduleDao(
  private val medicationDao: InMemoryMedicationDao = InMemoryMedicationDao(),
) : ScheduleDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<ScheduleWithTimes>>(emptyList())
  var scheduleInsertFailure: Exception? = null
  var onBeforeTransaction: (suspend () -> Unit)? = null

  override suspend fun insertMedication(entity: MedicationEntity): Long = medicationDao.insert(entity)

  override suspend fun insertSchedule(entity: ScheduleEntity): Long {
    scheduleInsertFailure?.let { throw it }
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

  @Suppress("TooGenericExceptionCaught")
  override suspend fun insertMedicationWithSchedule(
    medication: MedicationEntity,
    schedule: ScheduleEntity,
    times: List<ScheduleTimeEntity>,
  ): MedicationScheduleIds {
    onBeforeTransaction?.invoke()
    val medSnapshot = medicationDao.snapshot()
    val schedNextId = nextId
    val schedRows = rows.value
    return try {
      super.insertMedicationWithSchedule(medication, schedule, times)
    } catch (e: Throwable) {
      medicationDao.restore(medSnapshot)
      nextId = schedNextId
      rows.value = schedRows
      throw e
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
