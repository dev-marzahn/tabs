package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

internal data class RemainingDose(val daysFromToday: Int, val amount: Amount)

internal class DoseSource(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
) {
  fun observeChanges(): Flow<Unit> =
    combine(
      medicationRepository.observeAll(),
      scheduleRepository.observeChanges(),
      intakeRepository.observeChanges(),
    ) { _, _, _ -> }

  suspend fun loadRemainingDosesByMedication(timeZone: TimeZone): Map<Medication, Sequence<RemainingDose>> {
    val now = clock.now()
    val today = now.toLocalDateTime(timeZone).date
    val yesterday = now.dateOfDayBefore(timeZone)
    val answeredSlots = loadIntakes(yesterday).answeredSlots()
    return loadVersionsByMedication(now).mapValues { (_, versionsInSavedOrder) ->
      versionsInSavedOrder.asSequence()
        .flatMap { it.dosesShownUnansweredByDate(yesterday, timeZone) }
        .flatten()
        .filter { it.isStillDueAt(now) && it.slot !in answeredSlots }
        .map { dose ->
          val day = dose.fireAt.toLocalDateTime(timeZone).date
          RemainingDose(daysFromToday = today.daysUntil(day), amount = dose.amount)
        }
    }
  }

  suspend fun loadVersions(): List<ScheduleVersion> = loadVersionsByMedication(clock.now()).values.flatten()

  private suspend fun loadVersionsByMedication(now: Instant): Map<Medication, List<ScheduleVersion>> {
    val schedulesByMedicationId = scheduleRepository.getAll().groupBy { it.medicationId }
    return medicationRepository.getAll().associateWith { medication ->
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
