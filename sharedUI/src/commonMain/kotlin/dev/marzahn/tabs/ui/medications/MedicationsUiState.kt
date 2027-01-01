package dev.marzahn.tabs.ui.medications

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.MedicationNameComparator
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

internal fun MedicationsUiState.withArchivedStillAt(shown: MedicationsUiState): MedicationsUiState {
  if (this !is MedicationsUiState.Content || shown !is MedicationsUiState.Content) return this
  val archivedIds = archived.map { it.medication.id }.toSet()
  val stillActive = shown.active.filter { it.medication.id in archivedIds }
  val stillActiveIds = stillActive.map { it.medication.id }.toSet()
  return copy(
    active = (active + stillActive).sortedWith(compareBy(MedicationNameComparator) { it.medication }),
    archived = archived.filterNot { it.medication.id in stillActiveIds },
  )
}

sealed interface ActiveMedicationSchedule {
  data object AsNeeded : ActiveMedicationSchedule

  data class Scheduled(val schedule: Schedule) : ActiveMedicationSchedule
}

sealed interface MedicationItem {
  val medication: Medication
  val stockLevel: StockLevel?
  val isStockLow: Boolean
}

data class ActiveMedicationItem(
  override val medication: Medication,
  val schedule: ActiveMedicationSchedule,
  override val stockLevel: StockLevel?,
  override val isStockLow: Boolean,
) : MedicationItem

data class ArchivedMedicationItem(
  override val medication: Medication,
  val archivedDate: LocalDate,
  override val stockLevel: StockLevel? = null,
) : MedicationItem {
  override val isStockLow: Boolean get() = false
}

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
