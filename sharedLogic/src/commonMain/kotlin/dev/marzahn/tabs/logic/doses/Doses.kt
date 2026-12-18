package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class Doses(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  private val source = DoseSource(medicationRepository, scheduleRepository, intakeRepository)

  suspend fun dueAt(
    instant: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> =
    statusesAt(instant = instant, timeZone = timeZone)
      .filter { it.intake == null && instant < it.dose.missedAt }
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
    val schedules = source.loadSchedules()
    val intakesByRef = source.loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(schedules, candidateDates, timeZone, intakesByRef)
      .filter { dose -> dose.fireAt == targetMinute }
      .sortedWith(doseOrder)
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
  }

  suspend fun forDate(
    date: LocalDate,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> {
    val candidateDates = listOf(date.minus(1, DateTimeUnit.DAY), date)
    val schedules = source.loadSchedules()
    val intakesByRef = source.loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(schedules, candidateDates, timeZone, intakesByRef)
      .filter { dose -> dose.fireAt.toLocalDateTime(timeZone).date == date }
      .sortedWith(doseOrder)
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
  }

  suspend fun stillDueBefore(
    date: LocalDate,
    now: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> =
    forDate(date.minus(1, DateTimeUnit.DAY), timeZone)
      .filter { status ->
        status.intake == null && status.dose.fireAt <= now && now < status.dose.missedAt
      }

  suspend fun nextReminder(
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): ReminderGroup? {
    val searchStart = from.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY)
    val schedules = source.loadSchedules()
    val answeredSlots = source.loadIntakes(searchStart).answeredSlots()
    val earliestDoses = schedules.flatMap { (medication, schedule) ->
      earliestUnansweredDoses(medication, schedule, from, searchStart, timeZone, answeredSlots)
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

  suspend fun nextMissedAt(
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Instant? {
    val today = from.toLocalDateTime(timeZone).date
    val candidateDates = listOf(
      today.minus(1, DateTimeUnit.DAY),
      today,
    )
    val schedules = source.loadSchedules()
    val intakesByRef = source.loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(schedules, candidateDates, timeZone, intakesByRef)
      .filter { dose -> intakesByRef[dose.ref] == null && dose.fireAt <= from && dose.missedAt > from }
      .minOfOrNull { it.missedAt }
  }

  suspend fun nextDoseFor(
    medicationId: Long,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Dose? {
    val medication = medicationRepository.getById(medicationId) ?: return null
    val schedules = scheduleRepository
      .getForMedication(medicationId)
      .filter { isScheduledAndActive(medication, it) }
    val searchStart = from.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY)
    return if (schedules.isEmpty()) {
      null
    } else {
      val answeredSlots = source.loadIntakes(searchStart).answeredSlots()
      schedules
        .flatMap { schedule ->
          earliestUnansweredDoses(medication, schedule, from, searchStart, timeZone, answeredSlots)
        }
        .minWithOrNull(doseOrder)
    }
  }

  suspend fun nextDosePerMedicationAfter(
    date: LocalDate,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> {
    val startOfNextDay = startOfDay(date.plus(1, DateTimeUnit.DAY), timeZone)
    val effectiveFrom = maxOf(from, startOfNextDay)
    val schedules = source.loadSchedules().filter { (medication, schedule) ->
      isScheduledAndActive(medication, schedule)
    }
    val answeredSlots = source.loadIntakes(date).answeredSlots()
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
              answeredSlots = answeredSlots,
            )
          }
          .filter { dose -> dose.fireAt.toLocalDateTime(timeZone).date > date }
          .minWithOrNull(doseOrder)
      }
      .sortedWith(doseOrder)
  }
}
