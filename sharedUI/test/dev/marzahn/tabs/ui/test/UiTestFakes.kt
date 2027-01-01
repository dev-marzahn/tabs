package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.DoseRefColumns
import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.MedicationWithSchedules
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ReminderSnooze
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import dev.marzahn.tabs.logic.reminders.snoozeEndAfter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

internal class FakeClock(var now: Instant) : Clock {
  override fun now(): Instant = now
}

internal class FakeReminderScheduler : ReminderScheduler {
  override val exactAlarmsAllowed: Boolean = true
  var rescheduleCalls: Int = 0
  var rescheduleFailure: Exception? = null
  var heldUpBy: Job? = null

  override suspend fun reschedule() {
    rescheduleCalls++
    heldUpBy?.join()
    rescheduleFailure?.let { throw it }
  }
}

internal class FakeReminderSnooze(
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val screenWrites: ScreenWrites,
) : ReminderSnooze {
  val snoozedTimes = mutableListOf<LocalDateTime>()
  var failure: Exception? = null
  var heldUpBy: Job? = null

  override suspend fun snooze(dueAt: LocalDateTime): Instant? {
    heldUpBy?.join()
    screenWrites.ensureNotBasedOnReplacedData()
    failure?.let { throw it }
    val now = clock.now()
    val backAt = snoozeEndAfter(now)
    val due = doses.reminderDosesDue(dueAt, now, timeZoneProvider.current())
    if (!due.hasAnyStillDueAt(backAt)) return null
    snoozedTimes += dueAt
    return backAt
  }
}

internal class InMemoryTransactionRunner(
  private val medicationDao: InMemoryMedicationDao,
  private val scheduleDao: InMemoryScheduleDao,
) : TransactionRunner {
  @Suppress("TooGenericExceptionCaught")
  override suspend fun <T> runInTransaction(block: suspend () -> T): T {
    scheduleDao.onBeforeTransaction?.invoke()
    val medSnapshot = medicationDao.snapshot()
    val schedSnapshot = scheduleDao.snapshot()
    return try {
      block()
    } catch (e: Throwable) {
      medicationDao.restore(medSnapshot)
      scheduleDao.restore(schedSnapshot)
      throw e
    }
  }
}

internal class InMemoryMedicationDao(
  private val schedules: InMemoryScheduleDao,
) : MedicationDao {
  override fun observeWithSchedules() = combine(observeAll(), schedules.observeAll()) { _, _ ->
    val byMedication = schedules.getAll().groupBy { it.schedule.medicationId }
    getAll().map { MedicationWithSchedules(it, byMedication[it.id].orEmpty()) }
  }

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

  override suspend fun updateDetails(
    id: Long,
    name: String,
    strength: String?,
    form: MedicationForm,
    unit: String,
  ) {
    rows.value = rows.value
      .map { if (it.id == id) it.copy(name = name, strength = strength, form = form, unit = unit) else it }
      .sortedWith(compareBy<MedicationEntity> { it.name.lowercase() }.thenBy { it.id })
  }

  override suspend fun updateArchivedAt(id: Long, archivedAtEpochMillis: Long?) {
    rows.value = rows.value.map {
      if (it.id == id) it.copy(archivedAtEpochMillis = archivedAtEpochMillis) else it
    }
  }

  override suspend fun deleteById(id: Long) {
    rows.value = rows.value.filterNot { it.id == id }
  }

  var lookupFailure: Exception? = null

  override suspend fun getById(id: Long): MedicationEntity? {
    lookupFailure?.let { throw it }
    return rows.value.firstOrNull { it.id == id }
  }

  override suspend fun getAll(): List<MedicationEntity> = rows.value

  override fun observeAll(): Flow<List<MedicationEntity>> =
    rows.map { check(!failObserve); it }

  override fun observeActive(): Flow<List<MedicationEntity>> =
    observeAll().map { list -> list.filter { it.archivedAtEpochMillis == null } }

  override fun observeArchived(): Flow<List<MedicationEntity>> =
    observeAll().map { list ->
      list.filter { it.archivedAtEpochMillis != null }
        .sortedWith(
          compareByDescending<MedicationEntity> { it.archivedAtEpochMillis }
            .thenBy { it.name.lowercase() }
            .thenBy { it.id },
        )
    }
}

internal class InMemoryScheduleDao : ScheduleDao {
  private var nextId = 1L
  private val rows = MutableStateFlow<List<ScheduleWithTimes>>(emptyList())
  var scheduleInsertFailure: Exception? = null
  var onBeforeTransaction: (suspend () -> Unit)? = null

  internal fun snapshot(): Pair<Long, List<ScheduleWithTimes>> = nextId to rows.value

  internal fun restore(snapshot: Pair<Long, List<ScheduleWithTimes>>) {
    nextId = snapshot.first
    rows.value = snapshot.second
  }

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

  override suspend fun retainUnit(medicationId: Long, unit: String) {
    rows.value = rows.value.map { entry ->
      if (entry.schedule.medicationId == medicationId && entry.schedule.retainedUnit == null) {
        entry.copy(schedule = entry.schedule.copy(retainedUnit = unit))
      } else {
        entry
      }
    }
  }

  override suspend fun closeScheduleForEdit(scheduleId: Long, effectiveUntilEpochMillis: Long) {
    rows.value = rows.value.map { entry ->
      if (entry.schedule.id == scheduleId) {
        entry.copy(
          schedule = entry.schedule.copy(
            effectiveUntilEpochMillis = effectiveUntilEpochMillis,
            closedByArchive = false,
          ),
        )
      } else {
        entry
      }
    }
  }

  override suspend fun closeActiveForArchive(medicationId: Long, effectiveUntilEpochMillis: Long) {
    rows.value = rows.value.map { entry ->
      if (entry.schedule.medicationId == medicationId && entry.schedule.effectiveUntilEpochMillis == null) {
        entry.copy(
          schedule = entry.schedule.copy(
            effectiveUntilEpochMillis = effectiveUntilEpochMillis,
            closedByArchive = true,
          ),
        )
      } else {
        entry
      }
    }
  }

  override suspend fun deleteForMedication(medicationId: Long) {
    rows.value = rows.value.filterNot { it.schedule.medicationId == medicationId }
  }

  override suspend fun getActiveForMedication(medicationId: Long): ScheduleWithTimes? =
    rows.value.lastOrNull {
      it.schedule.medicationId == medicationId && it.schedule.effectiveUntilEpochMillis == null
    }

  override suspend fun getLastArchivedForMedication(medicationId: Long): ScheduleWithTimes? =
    rows.value.lastOrNull {
      it.schedule.medicationId == medicationId && it.schedule.closedByArchive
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
  var readFailure: Exception? = null
  var observeFailure: Exception? = null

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
  ): List<IntakeEntity> {
    readFailure?.let { throw it }
    return rows.value.filter { entity ->
      val scheduledAt = entity.dose?.scheduledAt ?: return@filter false
      scheduledAt >= fromDate && (toDateExclusive == null || scheduledAt < toDateExclusive)
    }
  }

  override suspend fun countForMedication(medicationId: Long): Int =
    rows.value.count { it.medicationId == medicationId }

  override suspend fun getUnscheduledInRange(
    fromEpochMillis: Long,
    toEpochMillisExclusive: Long,
  ): List<IntakeEntity> {
    readFailure?.let { throw it }
    return rows.value
      .filter {
        it.dose == null &&
          it.recordedAtEpochMillis >= fromEpochMillis &&
          it.recordedAtEpochMillis < toEpochMillisExclusive
      }
      .sortedWith(compareBy<IntakeEntity> { it.recordedAtEpochMillis }.thenBy { it.id })
  }

  override suspend fun getAll(): List<IntakeEntity> =
    rows.value.sortedByDescending { it.recordedAtEpochMillis }

  override suspend fun getEarliestScheduledAt(): String? = rows.value.mapNotNull { it.dose?.scheduledAt }.minOrNull()

  override suspend fun getEarliestUnscheduledEpochMillis(): Long? =
    rows.value.filter { it.dose == null }.minOfOrNull { it.recordedAtEpochMillis }

  override fun observeWhetherAny(): Flow<Boolean> = rows.map { intakes ->
    observeFailure?.let { throw it }
    intakes.isNotEmpty()
  }

  override suspend fun upsertForDose(entity: IntakeEntity, dose: DoseRefColumns): Long {
    writeFailure?.let { throw it }
    return super.upsertForDose(entity, dose)
  }

  override suspend fun getStock(medicationId: Long): StockEntity? = null
}
