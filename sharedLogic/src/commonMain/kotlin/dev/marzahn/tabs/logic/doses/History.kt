package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.DayLog
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationAdherence
import dev.marzahn.tabs.logic.model.UnscheduledIntake
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class History(
  private val doses: Doses,
  private val medicationRepository: MedicationRepository,
  scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val unscheduledIntakeRepository: UnscheduledIntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  private val source = DoseSource(medicationRepository, scheduleRepository, intakeRepository)

  suspend fun dayLog(
    date: LocalDate,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): DayLog {
    val medicationsById = medicationRepository.getAll().associateBy { it.id }
    val dayDoses = doses.forDate(date, timeZone)
    val unscheduled = unscheduledIntakeRepository
      .forDate(date, timeZone)
      .mapNotNull { intake ->
        val medication = medicationsById[intake.medicationId] ?: return@mapNotNull null
        UnscheduledIntake(intake = intake, medication = medication)
      }
      .sortedWith(
        compareBy<UnscheduledIntake> { it.intake.takenAt }
          .thenBy { it.medication.name.lowercase() }
          .thenBy { it.intake.id },
      )
    return DayLog(doses = dayDoses, unscheduledIntakes = unscheduled)
  }

  suspend fun earliestDate(
    timeZone: TimeZone = timeZoneProvider.current(),
  ): LocalDate? {
    val today = clock.now().toLocalDateTime(timeZone).date
    val allIntakes = intakeRepository.getAll()
    val earliestIntakeDate = allIntakes
      .map { intake ->
        val doseRef = intake.dose
        if (doseRef != null) {
          resolveFireInstant(doseRef.scheduledAt, timeZone).toLocalDateTime(timeZone).date
        } else {
          when (intake) {
            is Intake.Taken -> intake.takenAt.toLocalDateTime(timeZone).date
            is Intake.Skipped -> intake.skippedAt.toLocalDateTime(timeZone).date
          }
        }
      }
      .filter { it <= today }
      .minOrNull()
    val intakesByRef = allIntakes.associateByDoseRef()
    val allSchedules = source.loadSchedules()
    val archiveCutoffs = archiveCutoffsByMedication(allSchedules)
    val earliestDoseDate = allSchedules
      .mapNotNull { (medication, schedule) ->
        earliestVisibleDoseDate(
          medication,
          schedule,
          today,
          timeZone,
          intakesByRef,
          archiveCutoffs[medication.id].orEmpty(),
        )
      }
      .minOrNull()
    return listOfNotNull(earliestIntakeDate, earliestDoseDate).minOrNull()
  }

  suspend fun adherence(
    days: Int,
    now: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<MedicationAdherence> {
    require(days >= 1) { "Adherence window must be at least 1 day" }
    val today = now.toLocalDateTime(timeZone).date
    val startDate = today.minus(days - 1, DateTimeUnit.DAY)
    val schedules = source.loadSchedules()
    val eligibleMedications = schedules
      .filter { (medication, _) -> !medication.isArchived && !medication.isAsNeeded }
      .map { (medication, _) -> medication }
      .distinctBy { it.id }
      .sortedWith(compareBy<Medication> { it.name.lowercase() }.thenBy { it.id })
    if (eligibleMedications.isEmpty()) return emptyList()

    val eligibleIds = eligibleMedications.mapTo(mutableSetOf()) { it.id }
    val eligibleSchedules = schedules.filter { (medication, _) -> medication.id in eligibleIds }
    val candidateDates = buildList {
      var cursor = startDate.minus(1, DateTimeUnit.DAY)
      while (cursor <= today) {
        add(cursor)
        cursor = cursor.plus(1, DateTimeUnit.DAY)
      }
    }
    val intakesByRef = source.loadIntakes(candidateDates.first(), candidateDates.last())
    val dosesInWindow = dosesOn(eligibleSchedules, candidateDates, timeZone, intakesByRef)
      .filter { dose ->
        val localDate = dose.fireAt.toLocalDateTime(timeZone).date
        localDate in startDate..today
      }
      .map { dose -> DoseStatus(dose = dose, intake = intakesByRef[dose.ref]) }
      .groupBy { it.dose.medication.id }

    return eligibleMedications.map { medication ->
      var taken = 0
      var countable = 0
      for (status in dosesInWindow[medication.id].orEmpty()) {
        when (status.stateAt(now)) {
          is DoseState.Taken -> {
            taken += 1
            countable += 1
          }
          is DoseState.Skipped, DoseState.Missed -> countable += 1
          DoseState.Upcoming, DoseState.Due -> Unit
        }
      }
      MedicationAdherence(medication = medication, taken = taken, countable = countable)
    }
  }
}
