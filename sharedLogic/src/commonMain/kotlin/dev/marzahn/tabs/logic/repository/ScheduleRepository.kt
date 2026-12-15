package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class SavedMedicationWithSchedule(
  val medication: Medication,
  val schedule: Schedule,
  val reminderScheduled: Boolean,
)

class ScheduleRepository(
  private val scheduleDao: ScheduleDao,
  private val scheduleVersioning: ScheduleVersioning,
  private val medicationDao: MedicationDao,
  private val transactionRunner: TransactionRunner,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun addMedicationWithSchedule(
    medication: Medication,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate? = null,
  ): SavedMedicationWithSchedule {
    require(!medication.isAsNeeded) { "As-needed medication cannot have a schedule" }
    require(!medication.isArchived) { "Archived medication cannot have a schedule" }
    val payload = scheduleVersioning.buildPayload(
      medicationId = 0,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = clock.now(),
    )
    val (medicationId, savedSchedule) = transactionRunner.runInTransaction {
      val medId = medicationDao.insert(medication.copy(id = 0).toEntity())
      val schedule = scheduleVersioning.insert(payload, medicationId = medId)
      medId to schedule
    }
    val reminderScheduled = reminderScheduler.tryReschedule()
    return SavedMedicationWithSchedule(
      medication = medication.copy(id = medicationId),
      schedule = savedSchedule,
      reminderScheduled = reminderScheduled,
    )
  }

  suspend fun add(
    medicationId: Long,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate? = null,
  ): Schedule {
    val medication = requireNotNull(medicationDao.getById(medicationId)) {
      "Medication $medicationId not found"
    }
    require(!medication.isAsNeeded) { "As-needed medication cannot have a schedule" }
    require(medication.archivedAtEpochMillis == null) {
      "Archived medication cannot have a new schedule"
    }
    val payload = scheduleVersioning.buildPayload(
      medicationId = medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = clock.now(),
    )
    val saved = scheduleVersioning.insert(payload)
    reminderScheduler.reschedule()
    return saved
  }

  suspend fun edit(
    scheduleId: Long,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate? = null,
  ): Schedule {
    val existing = requireNotNull(scheduleDao.getById(scheduleId)) {
      "Schedule $scheduleId not found"
    }.toDomain()
    require(existing.isActive) { "Only an active schedule can be edited" }
    val medication = requireNotNull(medicationDao.getById(existing.medicationId)) {
      "Medication ${existing.medicationId} not found"
    }
    require(!medication.isAsNeeded) { "As-needed medication cannot have a schedule" }
    require(medication.archivedAtEpochMillis == null) {
      "Archived medication schedule cannot be edited"
    }
    val now = clock.now()
    val today = now.toLocalDateTime(timeZoneProvider.current()).date
    if (endDate != null) {
      require(endDate >= today) { "End date must not be before today" }
    }
    if (startDate != existing.startDate) {
      require(existing.startDate > today) {
        "Start date can only change while it is still to come"
      }
      require(startDate >= today) { "Start date must not be before today" }
    }
    val patternAnchorDate = when {
      dayPattern != existing.dayPattern -> maxOf(startDate, today)
      startDate != existing.startDate -> null
      else -> existing.patternAnchorDate
    }
    val saved = scheduleVersioning.replaceActive(
      existing = existing,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      patternAnchorDate = patternAnchorDate,
      now = now,
    )
    reminderScheduler.reschedule()
    return saved
  }

  suspend fun getById(id: Long): Schedule? = scheduleDao.getById(id)?.toDomain()

  suspend fun getActiveForMedication(medicationId: Long): Schedule? =
    scheduleDao.getActiveForMedication(medicationId)?.toDomain()

  suspend fun getForMedication(medicationId: Long): List<Schedule> =
    scheduleDao.getForMedication(medicationId).map { it.toDomain() }

  suspend fun getAll(): List<Schedule> = scheduleDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Schedule>> =
    scheduleDao.observeAll().map { list -> list.map { it.toDomain() } }
}
