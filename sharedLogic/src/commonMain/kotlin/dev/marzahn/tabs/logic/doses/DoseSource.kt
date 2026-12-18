package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal class DoseSource(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
) {
  suspend fun loadSchedules(): List<Pair<Medication, Schedule>> {
    val medicationsById = medicationRepository.getAll().associateBy { it.id }
    return scheduleRepository.getAll().mapNotNull { schedule ->
      val medication = medicationsById[schedule.medicationId] ?: return@mapNotNull null
      medication to schedule
    }
  }

  suspend fun loadIntakes(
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
