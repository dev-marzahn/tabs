package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.DayLog
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationAdherence
import dev.marzahn.tabs.logic.model.MedicationAdherencePair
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

  suspend fun adherenceWindows(
    shortDays: Int,
    longDays: Int,
    now: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<MedicationAdherencePair> {
    require(shortDays >= 1) { "Short adherence window must be at least 1 day" }
    require(longDays >= shortDays) { "Long adherence window must be at least as long as short window" }
    val today = now.toLocalDateTime(timeZone).date
    val shortStart = today.minus(shortDays - 1, DateTimeUnit.DAY)
    val longStart = today.minus(longDays - 1, DateTimeUnit.DAY)
    val loaded = loadAdherenceStatuses(longStart, today, timeZone) ?: return emptyList()
    return loaded.medications.map { medication ->
      val statuses = loaded.statusesByMedId[medication.id].orEmpty()
      MedicationAdherencePair(
        medication = medication,
        shortWindow = countAdherence(medication, statuses, shortStart, today, now),
        longWindow = countAdherence(medication, statuses, longStart, today, now),
      )
    }
  }

  private suspend fun loadAdherenceStatuses(
    startDate: LocalDate,
    today: LocalDate,
    timeZone: TimeZone,
  ): LoadedAdherenceStatuses? {
    val schedules = source.loadSchedules()
    val eligibleMedications = schedules
      .filter { (medication, _) -> !medication.isArchived && !medication.isAsNeeded }
      .map { (medication, _) -> medication }
      .distinctBy { it.id }
      .sortedWith(compareBy<Medication> { it.name.lowercase() }.thenBy { it.id })
    if (eligibleMedications.isEmpty()) return null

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
    val statusesByMedId = dosesOn(eligibleSchedules, candidateDates, timeZone, intakesByRef)
      .mapNotNull { dose ->
        val localDate = dose.fireAt.toLocalDateTime(timeZone).date
        if (localDate in startDate..today) {
          DatedDoseStatus(localDate, DoseStatus(dose = dose, intake = intakesByRef[dose.ref]))
        } else {
          null
        }
      }
      .groupBy { it.status.dose.medication.id }
    return LoadedAdherenceStatuses(eligibleMedications, statusesByMedId)
  }

  private fun countAdherence(
    medication: Medication,
    statuses: List<DatedDoseStatus>,
    startDate: LocalDate,
    today: LocalDate,
    now: Instant,
  ): MedicationAdherence {
    var taken = 0
    var skipped = 0
    var missed = 0
    for (dated in statuses) {
      if (dated.localDate !in startDate..today) continue
      when (dated.status.stateAt(now)) {
        is DoseState.Taken -> taken += 1
        is DoseState.Skipped -> skipped += 1
        DoseState.Missed -> missed += 1
        DoseState.Upcoming, DoseState.Due -> Unit
      }
    }
    return MedicationAdherence(
      medication = medication,
      taken = taken,
      skipped = skipped,
      missed = missed,
    )
  }

  private data class DatedDoseStatus(
    val localDate: LocalDate,
    val status: DoseStatus,
  )

  private data class LoadedAdherenceStatuses(
    val medications: List<Medication>,
    val statusesByMedId: Map<Long, List<DatedDoseStatus>>,
  )
}
