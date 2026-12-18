package dev.marzahn.tabs.ui.medications

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

sealed interface MedicationsUiState {
  data object Loading : MedicationsUiState

  data object Error : MedicationsUiState

  data class Content(
    val active: List<ActiveMedicationItem>,
    val archived: List<ArchivedMedicationItem>,
    val restoringIds: Set<Long>,
  ) : MedicationsUiState {
    val isEmpty: Boolean get() = active.isEmpty() && archived.isEmpty()
  }
}

sealed interface ActiveMedicationSchedule {
  data object AsNeeded : ActiveMedicationSchedule

  data class Scheduled(val schedule: Schedule) : ActiveMedicationSchedule
}

data class ActiveMedicationItem(
  val medication: Medication,
  val schedule: ActiveMedicationSchedule,
)

data class ArchivedMedicationItem(
  val medication: Medication,
  val archivedDate: LocalDate,
)

data class RestoreNotice(
  val id: Long,
  val medicationId: Long,
  val medicationName: String,
  val outcome: RestoreOutcome,
  val noticeDate: LocalDate,
)

sealed interface RestoreOutcome {
  data class Scheduled(val nextDoseAt: LocalDateTime) : RestoreOutcome

  data object ScheduleEnded : RestoreOutcome

  data object AsNeeded : RestoreOutcome

  data object ReminderFailed : RestoreOutcome

  data object NextDoseUnavailable : RestoreOutcome

  data object RestoreFailed : RestoreOutcome
}

internal sealed interface ScheduleTimesSummary {
  data class UniformAmount(val amountText: String, val times: List<String>) : ScheduleTimesSummary

  data class PerTimeAmounts(val entries: List<Pair<String, String>>) : ScheduleTimesSummary
}

internal data class ScheduleSummaryStrings(
  val asNeeded: String,
  val everyDay: String,
  val everyNDays: (Int) -> String,
  val weekdayShort: (DayOfWeek) -> String,
  val listSeparator: String,
  val pair: (String, String) -> String,
  val amountAtTimes: (String, String) -> String,
  val summary: (String, String) -> String,
)
