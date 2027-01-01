package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.MedicationNameComparator
import dev.marzahn.tabs.ui.common.medicationsOnEveryChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

class HomeMedications(val all: List<Medication>, val lowOnStock: List<LowStock>)

class HomeScheduleLoader(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val unscheduledIntakeRepository: UnscheduledIntakeRepository,
  private val doses: Doses,
  private val lowStocks: LowStocks,
) {

  fun observeMedications(): Flow<HomeMedications> = combine(
    medicationsOnEveryChange(medicationRepository, scheduleRepository, intakeRepository),
    lowStocks.observe(),
    ::HomeMedications,
  )

  suspend fun loadBody(
    medications: HomeMedications,
    now: Instant,
    timeZone: TimeZone,
  ): HomeBody {
    val activeMedications = medications.all.filterNot { it.isArchived }
    return when {
      medications.all.isEmpty() -> HomeBody.Empty
      activeMedications.isEmpty() -> HomeBody.AllArchived
      else -> loadSchedule(medications, activeMedications, now, timeZone)
    }
  }

  private suspend fun loadSchedule(
    medications: HomeMedications,
    activeMedications: List<Medication>,
    now: Instant,
    timeZone: TimeZone,
  ): HomeBody.Schedule {
    val today = now.toLocalDateTime(timeZone).date
    val yesterdayDoses = doses.stillDueBefore(today, now, timeZone).withoutArchived()
    val todayDoses = doses.forDate(today, timeZone).withoutArchived()
    val unscheduled = loadUnscheduledIntakes(medications.all, today, timeZone)

    val yesterdayGroups = buildDoseGroups(yesterdayDoses, isYesterday = true, now = now, timeZone = timeZone)
    val todayGroups = mergeUnscheduledIntakes(
      doseGroups = buildDoseGroups(todayDoses, isYesterday = false, now = now, timeZone = timeZone),
      unscheduled = unscheduled,
    )

    return HomeBody.Schedule(
      groups = yesterdayGroups + todayGroups,
      asNeededMedications = activeMedications
        .filter { it.isAsNeeded }
        .sortedWith(MedicationNameComparator),
      nextMedications = loadNextMedications(today, todayDoses, now, timeZone),
      showNoDosesToday = yesterdayDoses.isEmpty() && todayDoses.isEmpty(),
      lowStocks = medications.lowOnStock.sortedWith(SoonestToRunOut),
    )
  }

  private suspend fun loadUnscheduledIntakes(
    medications: List<Medication>,
    today: LocalDate,
    timeZone: TimeZone,
  ): List<HomeUnscheduledItem> {
    val medicationsById = medications.associateBy { it.id }
    return unscheduledIntakeRepository.forDate(today, timeZone)
      .mapNotNull { intake ->
        val medication = medicationsById[intake.medicationId] ?: return@mapNotNull null
        HomeUnscheduledItem(
          intake = intake,
          medication = medication,
          takenAt = intake.takenAt.toLocalDateTime(timeZone).atMinute(),
        )
      }
      .sortedWith(
        compareBy<HomeUnscheduledItem> { it.intake.takenAt }
          .thenBy { it.medication.name.lowercase() }
          .thenBy { it.intake.id },
      )
  }

  private suspend fun loadNextMedications(
    today: LocalDate,
    todayDoses: List<DoseStatus>,
    now: Instant,
    timeZone: TimeZone,
  ): List<NextMedicationDose> {
    val medIdsWithDoseLeftToday = todayDoses
      .filter { it.stateAt(now) == DoseState.Due || it.stateAt(now) == DoseState.Upcoming }
      .mapTo(mutableSetOf()) { it.dose.medication.id }
    return doses.nextDosePerMedicationAfter(today, now, timeZone)
      .filter { it.medication.id !in medIdsWithDoseLeftToday }
      .map { dose ->
        NextMedicationDose(
          medication = dose.medication,
          amount = dose.amount,
          dueAt = dose.fireAt.toLocalDateTime(timeZone),
          fireAt = dose.fireAt,
        )
      }
  }
}

private val SoonestToRunOut = compareBy<LowStock> { it.reason !is LowStockReason.UsedUp }
  .thenBy(nullsLast()) { it.reason.daysLeft }
  .thenBy(MedicationNameComparator) { it.medication }

private fun List<DoseStatus>.withoutArchived(): List<DoseStatus> =
  filterNot { it.dose.medication.isArchived }

private fun LocalDateTime.atMinute(): LocalDateTime =
  LocalDateTime(date.year, date.month, date.day, hour, minute)

private fun mergeUnscheduledIntakes(
  doseGroups: List<HomeDoseGroup>,
  unscheduled: List<HomeUnscheduledItem>,
): List<HomeDoseGroup> {
  val intakesByMinute = unscheduled.groupBy { it.takenAt }
  val doseMinutes = doseGroups.mapTo(mutableSetOf()) { it.dueAt }
  val withIntakes = doseGroups.map { group ->
    group.copy(unscheduledIntakes = intakesByMinute[group.dueAt].orEmpty())
  }
  val intakeOnlyGroups = intakesByMinute
    .filterKeys { it !in doseMinutes }
    .map { (minute, items) ->
      HomeDoseGroup(
        key = "intakes:$minute",
        dueAt = minute,
        isYesterday = false,
        hasDueDose = false,
        doses = emptyList(),
        unscheduledIntakes = items,
      )
    }
  return (withIntakes + intakeOnlyGroups).sortedBy { it.dueAt }
}

private fun buildDoseGroups(
  statuses: List<DoseStatus>,
  isYesterday: Boolean,
  now: Instant,
  timeZone: TimeZone,
): List<HomeDoseGroup> =
  statuses
    .groupBy { it.dose.fireAt }
    .entries
    .sortedBy { it.key }
    .map { (fireAt, groupStatuses) ->
      val items = groupStatuses.map { status ->
        HomeDoseItem(
          dose = status.dose,
          state = toDisplayState(status, now, timeZone),
          isYesterday = isYesterday,
        )
      }
      HomeDoseGroup(
        key = "${if (isYesterday) "yesterday" else "today"}:$fireAt",
        dueAt = fireAt.toLocalDateTime(timeZone),
        isYesterday = isYesterday,
        hasDueDose = items.any { it.state == DoseDisplayState.Due },
        doses = items,
      )
    }

private fun toDisplayState(
  status: DoseStatus,
  now: Instant,
  timeZone: TimeZone,
): DoseDisplayState =
  when (val state = status.stateAt(now)) {
    is DoseState.Taken -> DoseDisplayState.Taken(
      takenAt = state.intake.takenAt.toLocalDateTime(timeZone),
      recordedAfterMissed = state.intake.wasRecordedAfter(status.dose.missedAt),
    )
    is DoseState.Skipped -> DoseDisplayState.Skipped
    DoseState.Missed -> DoseDisplayState.Missed
    DoseState.Due -> DoseDisplayState.Due
    DoseState.Upcoming -> DoseDisplayState.Coming
  }

private fun Intake.Taken.wasRecordedAfter(missedAt: Instant): Boolean = recordedAt >= missedAt
