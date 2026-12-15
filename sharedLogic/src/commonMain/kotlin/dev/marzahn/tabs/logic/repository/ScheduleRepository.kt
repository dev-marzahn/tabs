package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.database.toTimeEntities
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

class ScheduleRepository(
  private val scheduleDao: ScheduleDao,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
) {
  suspend fun add(
    medicationId: Long,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate? = null,
  ): Schedule {
    val toInsert = Schedule(
      medicationId = medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = clock.now(),
    )
    val id = scheduleDao.insertWithTimes(toInsert.toEntity()) { scheduleId ->
      toInsert.toTimeEntities(scheduleId)
    }
    reminderScheduler.reschedule()
    return toInsert.copy(id = id)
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
