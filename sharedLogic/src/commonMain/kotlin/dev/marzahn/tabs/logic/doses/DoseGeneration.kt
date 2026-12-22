package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Schedule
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

internal fun dosesOn(
  versions: List<ScheduleVersion>,
  dates: List<LocalDate>,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
): List<Dose> {
  val generated = versions.flatMap { version ->
    dates.flatMap { date -> dosesOnScheduledDate(version, date, timeZone, intakesByRef.keys) }
  }
  val answeredSlots = intakesByRef.answeredSlots()
  if (answeredSlots.isEmpty()) return generated
  return generated.filter { it.ref in intakesByRef || it.slot !in answeredSlots }
}

internal fun earliestUnansweredDoses(
  version: ScheduleVersion,
  from: Instant,
  searchStart: LocalDate,
  timeZone: TimeZone,
  answeredSlots: Set<DoseSlot>,
): List<Dose> {
  if (!version.isScheduledAndActive) return emptyList()
  val schedule = version.schedule
  var date = schedule.firstMatchingDateOnOrAfter(searchStart)
  var result: List<Dose> = emptyList()
  while (date != null && result.isEmpty()) {
    val unanswered = dosesOnScheduledDate(version, date, timeZone, answeredRefs = emptySet())
      .filter { dose -> dose.fireAt >= from && dose.slot !in answeredSlots }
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
  version: ScheduleVersion,
  today: LocalDate,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
): LocalDate? {
  val schedule = version.schedule
  val searchStart = maxOf(
    schedule.startDate,
    schedule.effectiveFrom.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY),
  )
  val endBound = version.endsAt?.toLocalDateTime(timeZone)?.date?.let { minOf(it, today) } ?: today
  var date = schedule.firstMatchingDateOnOrAfter(searchStart)
  while (date != null && date <= endBound) {
    val visible = dosesOnScheduledDate(version, date, timeZone, intakesByRef.keys)
      .map { it.fireAt.toLocalDateTime(timeZone).date }
      .filter { it <= today }
      .minOrNull()
    if (visible != null) return visible
    date = schedule.nextMatchingDateAfter(date)
  }
  return null
}

internal fun dosesOnScheduledDate(
  version: ScheduleVersion,
  date: LocalDate,
  timeZone: TimeZone,
  answeredRefs: Set<DoseRef>,
): List<Dose> {
  val (medication, schedule) = version
  if (!schedule.matchesDate(date)) return emptyList()
  val sortedTimes = schedule.times.sortedBy { it.time }
  return sortedTimes.mapIndexedNotNull { index, scheduleTime ->
    val scheduledAt = LocalDateTime(date, scheduleTime.time)
    val fireAt = resolveFireInstant(scheduledAt, timeZone)
    val missedAt = computeMissedAt(schedule, date, sortedTimes, index, timeZone)
    val ref = DoseRef(scheduleId = schedule.id, scheduledAt = scheduledAt)
    val visible = ref in answeredRefs || version.showsUnansweredDose(fireAt, missedAt)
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
