package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal val doseOrder: Comparator<Dose> =
  compareBy<Dose> { it.fireAt }
    .thenBy { it.scheduledAt }
    .thenBy { it.medication.name.lowercase() }
    .thenBy { it.medication.id }
    .thenBy { it.scheduleId }

internal fun List<Intake>.associateByDoseRef(): Map<DoseRef, Intake> =
  mapNotNull { intake -> intake.dose?.let { it to intake } }.toMap()

internal data class DoseSlot(val medicationId: Long, val scheduledAt: LocalDateTime)

private val Dose.slot get() = DoseSlot(medication.id, scheduledAt)

internal fun Map<DoseRef, Intake>.answeredSlots(): Set<DoseSlot> =
  entries.mapTo(mutableSetOf()) { (ref, intake) -> DoseSlot(intake.medicationId, ref.scheduledAt) }

internal fun isScheduledAndActive(
  medication: Medication,
  schedule: Schedule,
): Boolean = !medication.isArchived && !medication.isAsNeeded && schedule.isActive

internal fun computeMissedAt(
  schedule: Schedule,
  date: LocalDate,
  sortedTimes: List<ScheduleTime>,
  timeIndex: Int,
  timeZone: TimeZone,
): Instant =
  when {
    sortedTimes.size == 1 -> startOfDay(date.plus(1, DateTimeUnit.DAY), timeZone)
    timeIndex + 1 < sortedTimes.size ->
      resolveFireInstant(LocalDateTime(date, sortedTimes[timeIndex + 1].time), timeZone)
    else -> {
      val nextDay = date.plus(1, DateTimeUnit.DAY)
      if (schedule.matchesDate(nextDay)) {
        resolveFireInstant(LocalDateTime(nextDay, sortedTimes.first().time), timeZone)
      } else {
        startOfDay(date.plus(2, DateTimeUnit.DAY), timeZone)
      }
    }
  }

internal fun archiveCutoffsByMedication(
  schedules: List<Pair<Medication, Schedule>>,
): Map<Long, List<Instant>> = buildMap {
  val byMedication = schedules.groupBy(
    keySelector = { (medication, _) -> medication },
    valueTransform = { (_, schedule) -> schedule },
  )
  for ((medication, medicationSchedules) in byMedication) {
    val cutoffs = buildList {
      medication.archivedAt?.let(::add)
      medicationSchedules.forEach { schedule ->
        val closed = schedule.closed
        if (closed is ScheduleClosed.ByArchive) {
          add(closed.at)
        }
      }
    }
    if (cutoffs.isNotEmpty()) {
      put(medication.id, cutoffs)
    }
  }
}

internal fun dosesOn(
  schedules: List<Pair<Medication, Schedule>>,
  dates: List<LocalDate>,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
): List<Dose> {
  val archiveCutoffs = archiveCutoffsByMedication(schedules)
  val generated = schedules.flatMap { (medication, schedule) ->
    val medicationArchiveCutoffs = archiveCutoffs[medication.id].orEmpty()
    dates.flatMap { date ->
      dosesOnScheduledDate(medication, schedule, date, timeZone, intakesByRef, medicationArchiveCutoffs)
    }
  }
  val answeredSlots = intakesByRef.answeredSlots()
  if (answeredSlots.isEmpty()) return generated
  return generated.filter { it.ref in intakesByRef || it.slot !in answeredSlots }
}

internal fun earliestUnansweredDoses(
  medication: Medication,
  schedule: Schedule,
  from: Instant,
  searchStart: LocalDate,
  timeZone: TimeZone,
  answeredSlots: Set<DoseSlot>,
): List<Dose> {
  if (!isScheduledAndActive(medication, schedule)) return emptyList()
  var date = schedule.firstMatchingDateOnOrAfter(searchStart)
  var result: List<Dose> = emptyList()
  while (date != null && result.isEmpty()) {
    val unanswered = dosesOnScheduledDate(
      medication = medication,
      schedule = schedule,
      date = date,
      timeZone = timeZone,
      intakesByRef = emptyMap(),
      archiveCutoffs = emptyList(),
    ).filter { dose -> dose.fireAt >= from && dose.slot !in answeredSlots }
    if (unanswered.isNotEmpty()) {
      val minFireAt = unanswered.minOf { it.fireAt }
      result = unanswered.filter { it.fireAt == minFireAt }
    } else {
      date = schedule.nextMatchingDateAfter(date)
    }
  }
  return result
}

internal fun earliestVisibleDoseDate(
  medication: Medication,
  schedule: Schedule,
  today: LocalDate,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
  archiveCutoffs: List<Instant>,
): LocalDate? {
  val searchStart = maxOf(
    schedule.startDate,
    schedule.effectiveFrom.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY),
  )
  val endBound = schedule.closed?.at?.toLocalDateTime(timeZone)?.date?.let { minOf(it, today) } ?: today
  var date = schedule.firstMatchingDateOnOrAfter(searchStart)
  while (date != null && date <= endBound) {
    val visible = dosesOnScheduledDate(medication, schedule, date, timeZone, intakesByRef, archiveCutoffs)
      .map { it.fireAt.toLocalDateTime(timeZone).date }
      .filter { it <= today }
      .minOrNull()
    if (visible != null) return visible
    date = schedule.nextMatchingDateAfter(date)
  }
  return null
}

internal fun dosesOnScheduledDate(
  medication: Medication,
  schedule: Schedule,
  date: LocalDate,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
  archiveCutoffs: List<Instant>,
): List<Dose> {
  if (!schedule.matchesDate(date)) return emptyList()
  val sortedTimes = schedule.times.sortedBy { it.time }
  return sortedTimes.mapIndexedNotNull { index, scheduleTime ->
    val scheduledAt = LocalDateTime(date, scheduleTime.time)
    val fireAt = resolveFireInstant(scheduledAt, timeZone)
    val missedAt = computeMissedAt(schedule, date, sortedTimes, index, timeZone)
    val ref = DoseRef(scheduleId = schedule.id, scheduledAt = scheduledAt)
    val hasIntake = intakesByRef[ref] != null
    val visible = hasIntake || isUnansweredDoseVisible(schedule, fireAt, missedAt, archiveCutoffs)
    if (!visible) return@mapIndexedNotNull null
    Dose(
      medication = schedule.retainedUnit?.let { medication.copy(unit = it) } ?: medication,
      scheduleId = schedule.id,
      scheduledAt = scheduledAt,
      fireAt = fireAt,
      amount = scheduleTime.amount,
      missedAt = missedAt,
    )
  }
}

private fun isUnansweredDoseVisible(
  schedule: Schedule,
  fireAt: Instant,
  missedAt: Instant,
  archiveCutoffs: List<Instant>,
): Boolean {
  val visibleInVersion = fireAt >= schedule.effectiveFrom && when (val closed = schedule.closed) {
    null -> true
    is ScheduleClosed.ByEdit -> fireAt < closed.at
    is ScheduleClosed.ByArchive -> fireAt < closed.at && missedAt <= closed.at
  }
  return visibleInVersion &&
    archiveCutoffs.none { archivedAt -> fireAt <= archivedAt && archivedAt < missedAt }
}
