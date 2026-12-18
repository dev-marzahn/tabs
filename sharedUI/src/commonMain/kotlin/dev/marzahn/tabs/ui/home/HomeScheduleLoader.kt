package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.common.DoseDisplayState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

class HomeScheduleLoader(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val doses: Doses,
  private val activeReminders: ActiveReminders,
) {

  fun observeMedications(): Flow<List<Medication>> = combine(
    medicationRepository.observeAll(),
    scheduleRepository.observeAll(),
    intakeRepository.observeAll(),
  ) { medications, _, _ -> medications }

  suspend fun loadBody(
    medications: List<Medication>,
    now: Instant,
    timeZone: TimeZone,
  ): HomeBody {
    if (medications.isEmpty()) return HomeBody.Empty

    val today = now.toLocalDateTime(timeZone).date
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    val yesterdayDoses = loadYesterdayActiveDoses(yesterday, timeZone)
    val todayDoses = doses.forDate(today, timeZone)

    val groups = buildDoseGroups(yesterdayDoses, isYesterday = true, now = now, timeZone = timeZone) +
      buildDoseGroups(todayDoses, isYesterday = false, now = now, timeZone = timeZone)
    val nextMedications = loadNextMedications(today, todayDoses, now, timeZone)

    return HomeBody.Schedule(
      groups = groups,
      nextMedications = nextMedications,
      showNoDosesToday = groups.isEmpty(),
    )
  }

  private suspend fun loadYesterdayActiveDoses(
    yesterday: LocalDate,
    timeZone: TimeZone,
  ): List<DoseStatus> {
    val activeYesterdayTimes = activeReminders.showingDueTimes()
    if (activeYesterdayTimes.isEmpty()) return emptyList()
    return doses.forDate(yesterday, timeZone).filter { status ->
      status.intake == null && status.dose.fireAt.toLocalDateTime(timeZone) in activeYesterdayTimes
    }
  }

  private suspend fun loadNextMedications(
    today: LocalDate,
    todayDoses: List<DoseStatus>,
    now: Instant,
    timeZone: TimeZone,
  ): List<NextMedicationDose> {
    val medIdsWithDoseLeftToday = todayDoses
      .filter { it.intake == null }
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
      val dueAt = fireAt.toLocalDateTime(timeZone)
      val items = groupStatuses.map { status ->
        HomeDoseItem(
          dose = status.dose,
          state = toDoseState(status, now, timeZone),
          isYesterday = isYesterday,
        )
      }
      HomeDoseGroup(
        key = "${if (isYesterday) "yesterday" else "today"}:$fireAt",
        dueAt = dueAt,
        isYesterday = isYesterday,
        hasDueDose = items.any { it.state == DoseDisplayState.Due },
        doses = items,
      )
    }

private fun toDoseState(
  status: DoseStatus,
  now: Instant,
  timeZone: TimeZone,
): DoseDisplayState =
  when (val intake = status.intake) {
    is Intake.Taken -> DoseDisplayState.Taken(intake.takenAt.toLocalDateTime(timeZone))
    is Intake.Skipped -> DoseDisplayState.Skipped
    null -> if (status.dose.fireAt <= now) DoseDisplayState.Due else DoseDisplayState.Coming
  }
