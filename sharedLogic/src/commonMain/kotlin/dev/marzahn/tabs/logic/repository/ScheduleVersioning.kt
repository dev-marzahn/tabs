package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.database.toTimeEntities
import dev.marzahn.tabs.logic.doses.truncateToMinute
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ScheduleVersioning(
  private val scheduleDao: ScheduleDao,
) {
  internal data class InsertPayload(
    val schedule: Schedule,
    val entity: ScheduleEntity,
    val timeEntities: List<ScheduleTimeEntity>,
  )

  internal fun buildPayload(
    medicationId: Long,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate?,
    effectiveFrom: Instant,
    patternAnchorDate: LocalDate? = null,
  ): InsertPayload {
    val schedule = Schedule(
      medicationId = medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = effectiveFrom,
      patternAnchorDate = patternAnchorDate,
    )
    return InsertPayload(
      schedule = schedule,
      entity = schedule.toEntity(),
      timeEntities = schedule.toTimeEntities(scheduleId = 0),
    )
  }

  internal suspend fun insert(
    payload: InsertPayload,
    medicationId: Long = payload.schedule.medicationId,
  ): Schedule {
    val entity = if (medicationId == payload.entity.medicationId) {
      payload.entity
    } else {
      payload.entity.copy(medicationId = medicationId)
    }
    val id = scheduleDao.insertWithTimes(entity, payload.timeEntities)
    return payload.schedule.copy(id = id, medicationId = medicationId)
  }

  internal suspend fun replaceActive(
    existing: Schedule,
    times: List<ScheduleTime>,
    dayPattern: DayPattern,
    startDate: LocalDate,
    endDate: LocalDate?,
    patternAnchorDate: LocalDate?,
    now: Instant,
    previousUnit: String? = null,
  ): Schedule {
    previousUnit?.let { scheduleDao.retainUnit(existing.medicationId, it) }
    val boundary = truncateToMinute(now) + 1.minutes
    val payload = buildPayload(
      medicationId = existing.medicationId,
      times = times,
      dayPattern = dayPattern,
      startDate = startDate,
      endDate = endDate,
      effectiveFrom = boundary,
      patternAnchorDate = patternAnchorDate,
    )
    val newId = scheduleDao.replaceSchedule(
      oldScheduleId = existing.id,
      effectiveUntilEpochMillis = maxOf(boundary, existing.effectiveFrom).toEpochMilliseconds(),
      newSchedule = payload.entity,
      newTimes = payload.timeEntities,
    )
    return payload.schedule.copy(id = newId)
  }

  internal suspend fun closeActiveForArchive(
    medicationId: Long,
    archivedAt: Instant,
  ): Boolean {
    val active = scheduleDao.getActiveForMedication(medicationId)?.toDomain() ?: return false
    val effectiveUntil = maxOf(archivedAt, active.effectiveFrom)
    scheduleDao.closeActiveForArchive(medicationId, effectiveUntil.toEpochMilliseconds())
    return true
  }

  internal suspend fun restoreArchived(
    medicationId: Long,
    restoredAt: Instant,
  ): Schedule? {
    val lastArchived = scheduleDao.getLastArchivedForMedication(medicationId)?.toDomain() ?: return null
    val restored = lastArchived.copy(
      id = 0,
      effectiveFrom = restoredAt,
      closed = null,
    )
    val id = scheduleDao.insertWithTimes(restored.toEntity(), restored.toTimeEntities(scheduleId = 0))
    return restored.copy(id = id)
  }

  internal suspend fun replaceForUnitChange(
    medicationId: Long,
    previousUnit: String,
    replacementAmountsByTime: Map<LocalTime, Amount>?,
    now: Instant,
  ): Boolean {
    val active = scheduleDao.getActiveForMedication(medicationId)?.toDomain()
    val archived = if (active == null) {
      scheduleDao.getLastArchivedForMedication(medicationId)?.toDomain()
    } else {
      null
    }
    return when {
      active != null -> {
        replaceActive(
          existing = active,
          previousUnit = previousUnit,
          times = reenterAmounts(active.times, replacementAmountsByTime),
          dayPattern = active.dayPattern,
          startDate = active.startDate,
          endDate = active.endDate,
          patternAnchorDate = active.patternAnchorDate,
          now = now,
        )
        true
      }
      archived != null -> {
        scheduleDao.retainUnit(medicationId, previousUnit)
        val replacementArchived = archived.copy(
          id = 0,
          times = reenterAmounts(archived.times, replacementAmountsByTime),
          retainedUnit = null,
          effectiveFrom = now,
          closed = ScheduleClosed.ByArchive(now),
        )
        scheduleDao.insertWithTimes(
          replacementArchived.toEntity(),
          replacementArchived.toTimeEntities(scheduleId = 0),
        )
        false
      }
      else -> false
    }
  }

  internal suspend fun deleteForMedication(medicationId: Long): Boolean {
    val hadActive = scheduleDao.getActiveForMedication(medicationId) != null
    scheduleDao.deleteForMedication(medicationId)
    return hadActive
  }

  private fun reenterAmounts(
    existingTimes: List<ScheduleTime>,
    replacementAmountsByTime: Map<LocalTime, Amount>?,
  ): List<ScheduleTime> {
    val amounts = requireNotNull(replacementAmountsByTime) {
      "Changing unit requires re-entering every schedule amount"
    }
    val expectedTimes = existingTimes.mapTo(mutableSetOf()) { it.time }
    require(amounts.keys == expectedTimes) {
      "Replacement amounts must match the schedule's existing times"
    }
    return existingTimes.map { existingTime ->
      ScheduleTime(time = existingTime.time, amount = amounts.getValue(existingTime.time))
    }
  }
}
