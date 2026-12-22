package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.time.Clock

internal class DoseSource(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
) {
  suspend fun loadVersions(): List<ScheduleVersion> {
    val now = clock.now()
    val schedulesByMedicationId = scheduleRepository.getAll().groupBy { it.medicationId }
    return medicationRepository.getAll().flatMap { medication ->
      scheduleVersionsOf(medication, schedulesByMedicationId[medication.id].orEmpty(), now)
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
