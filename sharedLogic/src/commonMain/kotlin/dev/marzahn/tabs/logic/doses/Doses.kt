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
  medicationRepository: MedicationRepository,
  scheduleRepository: ScheduleRepository,
  intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  internal val source = DoseSource(medicationRepository, scheduleRepository, intakeRepository, clock)

  suspend fun dueAt(
    instant: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> =
    statusesAt(instant = instant, timeZone = timeZone)
      .filter { it.isStillDueAt(instant) }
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
    return statusesOn(candidateDates, timeZone) { it.fireAt == targetMinute }
  }

  suspend fun forDate(
    date: LocalDate,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> {
    val candidateDates = listOf(date.minus(1, DateTimeUnit.DAY), date)
    return statusesOn(candidateDates, timeZone) { it.fireAt.toLocalDateTime(timeZone).date == date }
  }

  private suspend fun statusesOn(
    candidateDates: List<LocalDate>,
    timeZone: TimeZone,
    matches: (Dose) -> Boolean,
  ): List<DoseStatus> = candidateStatuses(candidateDates, timeZone)
    .filter { matches(it.dose) }
    .sortedWith(compareBy(doseOrder) { it.dose })

  private suspend fun candidateStatuses(
    candidateDates: List<LocalDate>,
    timeZone: TimeZone,
  ): List<DoseStatus> {
    val versions = source.loadVersions()
    val intakesByRef = source.loadIntakes(candidateDates.first(), candidateDates.last())
    return dosesOn(versions, candidateDates, timeZone, intakesByRef)
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
  }

  suspend fun stillDueBefore(
    date: LocalDate,
    now: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<DoseStatus> =
    forDate(date.minus(1, DateTimeUnit.DAY), timeZone)
      .filter { it.isDueAt(now) }

  suspend fun nextReminder(
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): ReminderGroup? {
    val earliestDoses = earliestDosesPerVersion(from, timeZone)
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
    return candidateStatuses(candidateDates, timeZone)
      .filter { it.isDueAt(from) }
      .minOfOrNull { it.dose.missedAt }
  }

  suspend fun nextDoseFor(
    medicationId: Long,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Dose? = earliestDosesPerVersion(from, timeZone)
    .filter { it.medication.id == medicationId }
    .minWithOrNull(doseOrder)

  suspend fun nextDosePerMedicationAfter(
    date: LocalDate,
    from: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Dose> {
    val startOfNextDay = startOfDay(date.plus(1, DateTimeUnit.DAY), timeZone)
    return earliestDosesPerVersion(maxOf(from, startOfNextDay), timeZone)
      .groupBy { it.medication.id }
      .values
      .map { it.minWith(doseOrder) }
      .sortedWith(doseOrder)
  }

  private suspend fun earliestDosesPerVersion(from: Instant, timeZone: TimeZone): List<Dose> {
    val searchStart = from.toLocalDateTime(timeZone).date.minus(1, DateTimeUnit.DAY)
    val answeredSlots = source.loadIntakes(searchStart).answeredSlots()
    return source.loadVersions().flatMap { version ->
      earliestUnansweredDoses(version, from, searchStart, timeZone, answeredSlots)
    }
  }
}
