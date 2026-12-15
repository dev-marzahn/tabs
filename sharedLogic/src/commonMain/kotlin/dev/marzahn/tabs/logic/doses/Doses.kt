package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private val doseOrder: Comparator<Dose> =
  compareBy<Dose> { it.fireAt }
    .thenBy { it.scheduledAt }
    .thenBy { it.medication.name.lowercase() }
    .thenBy { it.medication.id }
    .thenBy { it.scheduleId }

class Doses(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun dueAt(
    instant: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> =
    statusesAt(instant = instant, timeZone = timeZone)
      .filter { it.intake == null }
      .map { it.dose }

  suspend fun statusesAt(
    instant: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> {
    val targetMinute = truncateToMinute(instant)
    val localDate = targetMinute.toLocalDateTime(timeZone).date
    val candidateDates = listOf(
      localDate.minus(1, DateTimeUnit.DAY),
      localDate,
      localDate.plus(1, DateTimeUnit.DAY),
    )
    val schedules = loadSchedules()
    val intakesByRef = loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(schedules, candidateDates, timeZone)
      .filter { dose -> dose.fireAt == targetMinute }
      .sortedWith(doseOrder)
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
  }

  suspend fun forDate(
    date: LocalDate,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> {
    val candidateDates = listOf(date.minus(1, DateTimeUnit.DAY), date)
    val schedules = loadSchedules()
    val intakesByRef = loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(schedules, candidateDates, timeZone)
      .filter { dose -> dose.fireAt.toLocalDateTime(timeZone).date == date }
      .sortedWith(doseOrder)
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
  }

  suspend fun nextReminder(
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): ReminderGroup? {
    val searchStart = from.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY)
    val schedules = loadSchedules()
    val intakesByRef = loadIntakes(searchStart)
    val earliestDoses = schedules.flatMap { (medication, schedule) ->
      earliestUnansweredDoses(medication, schedule, from, searchStart, timeZone, intakesByRef)
    }
    val nextFireAt = earliestDoses.minOfOrNull { it.fireAt } ?: return null
    val groupDoses = earliestDoses
      .filter { it.fireAt == nextFireAt }
      .sortedWith(doseOrder)
    return ReminderGroup(
      dueAt = nextFireAt.toLocalDateTime(timeZone),
      fireAt = nextFireAt,
      doses = groupDoses,
    )
  }

  suspend fun nextDoseFor(
    medicationId: Long,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Dose? {
    val medication = medicationRepository.getById(medicationId) ?: return null
    val schedules = scheduleRepository.getForMedication(medicationId)
    val searchStart = from.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY)
    return if (schedules.isEmpty()) {
      null
    } else {
      val intakesByRef = loadIntakes(searchStart)
      schedules
        .flatMap { schedule ->
          earliestUnansweredDoses(medication, schedule, from, searchStart, timeZone, intakesByRef)
        }
        .minWithOrNull(doseOrder)
    }
  }

  suspend fun nextDosePerMedicationAfter(
    date: LocalDate,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> {
    val nextDate = date.plus(1, DateTimeUnit.DAY)
    val startOfNextDay = resolveFireInstant(LocalDateTime(nextDate, LocalTime(0, 0)), timeZone)
    val effectiveFrom = maxOf(from, startOfNextDay)
    val schedules = loadSchedules()
    val intakesByRef = loadIntakes(date)
    return schedules
      .groupBy { (medication, _) -> medication.id }
      .values
      .mapNotNull { medSchedules ->
        medSchedules
          .flatMap { (medication, schedule) ->
            earliestUnansweredDoses(
              medication = medication,
              schedule = schedule,
              from = effectiveFrom,
              searchStart = date,
              timeZone = timeZone,
              intakesByRef = intakesByRef,
            )
          }
          .filter { dose -> dose.fireAt.toLocalDateTime(timeZone).date > date }
          .minWithOrNull(doseOrder)
      }
      .sortedWith(doseOrder)
  }

  private suspend fun loadSchedules(): List<Pair<Medication, Schedule>> {
    val medicationsById = medicationRepository.getAll().associateBy { it.id }
    return scheduleRepository.getAll().mapNotNull { schedule ->
      val medication = medicationsById[schedule.medicationId] ?: return@mapNotNull null
      medication to schedule
    }
  }

  private suspend fun loadIntakes(
    fromInclusive: LocalDate,
    toInclusive: LocalDate? = null,
  ): Map<DoseRef, Intake> =
    intakeRepository
      .getForScheduledRange(
        fromInclusive = fromInclusive,
        toExclusive = toInclusive?.plus(1, DateTimeUnit.DAY),
      )
      .associateByDoseRef()
}

private fun List<Intake>.associateByDoseRef(): Map<DoseRef, Intake> =
  mapNotNull { intake -> intake.dose?.let { it to intake } }.toMap()

private fun dosesOn(
  schedules: List<Pair<Medication, Schedule>>,
  dates: List<LocalDate>,
  timeZone: TimeZone,
): List<Dose> =
  schedules.flatMap { (medication, schedule) ->
    dates.flatMap { date -> dosesOnScheduledDate(medication, schedule, date, timeZone) }
  }

private fun earliestUnansweredDoses(
  medication: Medication,
  schedule: Schedule,
  from: Instant,
  searchStart: LocalDate,
  timeZone: TimeZone,
  intakesByRef: Map<DoseRef, Intake>,
): List<Dose> {
  var date = schedule.firstMatchingDateOnOrAfter(searchStart)
  var result: List<Dose> = emptyList()
  while (date != null && result.isEmpty()) {
    val unanswered = dosesOnScheduledDate(medication, schedule, date, timeZone)
      .filter { dose -> dose.fireAt >= from && intakesByRef[dose.ref] == null }
    if (unanswered.isNotEmpty()) {
      val minFireAt = unanswered.minOf { it.fireAt }
      result = unanswered.filter { it.fireAt == minFireAt }
    } else {
      date = schedule.nextMatchingDateAfter(date)
    }
  }
  return result
}

private fun dosesOnScheduledDate(
  medication: Medication,
  schedule: Schedule,
  date: LocalDate,
  timeZone: TimeZone,
): List<Dose> {
  if (!schedule.matchesDate(date)) return emptyList()
  return schedule.times.mapNotNull { scheduleTime ->
    val scheduledAt = LocalDateTime(date, scheduleTime.time)
    val fireAt = resolveFireInstant(scheduledAt, timeZone)
    if (fireAt < schedule.effectiveFrom) {
      return@mapNotNull null
    }
    Dose(
      medication = medication,
      scheduleId = schedule.id,
      scheduledAt = scheduledAt,
      fireAt = fireAt,
      amount = scheduleTime.amount,
    )
  }
}
