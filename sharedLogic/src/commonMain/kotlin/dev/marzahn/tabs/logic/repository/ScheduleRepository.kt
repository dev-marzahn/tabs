package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.database.toTimeEntities
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

data class SavedMedicationWithSchedule(
  val medication: Medication,
  val schedule: Schedule,
  val reminderScheduled: Boolean,
)

class ScheduleRepository(
  private val scheduleDao: ScheduleDao,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
) {
  private data class ScheduleInsertPayload(
    val schedule: Schedule,
    val entity: ScheduleEntity,
    val timeEntities: List<ScheduleTimeEntity>,
  )

  suspend fun addMedicationWithSchedule(
    medication: Medication,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate? = null,
  ): SavedMedicationWithSchedule {
    val payload = buildScheduleInsertPayload(
      medicationId = 0,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
    )
    val ids = scheduleDao.insertMedicationWithSchedule(
      medication = medication.copy(id = 0).toEntity(),
      schedule = payload.entity,
      times = payload.timeEntities,
    )
    val reminderScheduled = rescheduleAfterCommit()
    return SavedMedicationWithSchedule(
      medication = medication.copy(id = ids.medicationId),
      schedule = payload.schedule.copy(id = ids.scheduleId, medicationId = ids.medicationId),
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
    val payload = buildScheduleInsertPayload(
      medicationId = medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
    )
    val id = scheduleDao.insertWithTimes(payload.entity, payload.timeEntities)
    reminderScheduler.reschedule()
    return payload.schedule.copy(id = id)
  }

  private fun buildScheduleInsertPayload(
    medicationId: Long,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate?,
  ): ScheduleInsertPayload {
    val schedule = Schedule(
      medicationId = medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = clock.now(),
    )
    return ScheduleInsertPayload(
      schedule = schedule,
      entity = schedule.toEntity(),
      timeEntities = schedule.toTimeEntities(scheduleId = 0),
    )
  }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun rescheduleAfterCommit(): Boolean =
    try {
      reminderScheduler.reschedule()
      true
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }

  suspend fun delete(id: Long) {
    scheduleDao.deleteSchedule(id)
    reminderScheduler.reschedule()
  }

  suspend fun getById(id: Long): Schedule? = scheduleDao.getById(id)?.toDomain()

  suspend fun getForMedication(medicationId: Long): List<Schedule> =
    scheduleDao.getForMedication(medicationId).map { it.toDomain() }

  suspend fun getAll(): List<Schedule> = scheduleDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Schedule>> =
    scheduleDao.observeAll().map { list -> list.map { it.toDomain() } }
}
