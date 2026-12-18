package dev.marzahn.tabs.ui.history

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationAdherence
import dev.marzahn.tabs.ui.common.DoseDisplayState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

enum class HistoryTab {
  ByDay,
  Adherence,
}

sealed interface HistoryUiState {
  data object Loading : HistoryUiState
  data object Error : HistoryUiState
  data class Content(
    val selectedTab: HistoryTab,
    val today: LocalDate,
    val selectedDate: LocalDate,
    val earliestDate: LocalDate?,
    val minDate: LocalDate,
    val canGoPrevious: Boolean,
    val canGoNext: Boolean,
    val dayGroups: List<HistoryTimeGroup>,
    val adherenceItems: List<HistoryAdherenceItem>,
    val missedSheet: MissedDoseSheetState?,
    val writeErrorId: Int?,
  ) : HistoryUiState
}

data class HistoryTimeGroup(
  val key: String,
  val time: LocalTime,
  val hasDueDose: Boolean,
  val entries: List<HistoryEntry>,
)

sealed interface HistoryEntry {
  val key: String

  data class ScheduledDose(
    override val key: String,
    val dose: Dose,
    val state: DoseDisplayState,
    val canOpenSheet: Boolean,
  ) : HistoryEntry

  data class Unscheduled(
    override val key: String,
    val medication: Medication,
    val amount: Amount,
    val takenAt: LocalDateTime,
  ) : HistoryEntry
}

data class HistoryAdherenceItem(
  val medication: Medication,
  val last7Days: MedicationAdherence,
  val last30Days: MedicationAdherence,
) {
  val hasAnyCountable: Boolean
    get() = last7Days.countable > 0 || last30Days.countable > 0
}

sealed interface MissedDoseSheetState {
  val dose: Dose
  val doseDate: LocalDate
  val isToday: Boolean

  data class MarkTaken(
    override val dose: Dose,
    override val doseDate: LocalDate,
    override val isToday: Boolean,
    val selectedDate: LocalDate,
    val selectedTime: LocalTime,
    val isNow: Boolean,
    val isLaterThanNow: Boolean,
  ) : MissedDoseSheetState

  data class RecordedAfterMissed(
    override val dose: Dose,
    override val doseDate: LocalDate,
    override val isToday: Boolean,
    val takenAt: LocalDateTime,
  ) : MissedDoseSheetState
}

internal class MissedSheetActions(
  val onSelectDate: (LocalDate) -> Unit,
  val onSelectTime: (LocalTime) -> Unit,
  val onConfirmTake: () -> Unit,
  val onClearAnswer: () -> Unit,
  val onDismiss: () -> Unit,
)

internal class HistoryScreenActions(
  val onBack: () -> Unit,
  val onSelectTab: (HistoryTab) -> Unit,
  val onPreviousDay: () -> Unit,
  val onNextDay: () -> Unit,
  val onSelectDate: (LocalDate) -> Unit,
  val onOpenMissedSheet: (HistoryEntry.ScheduledDose) -> Unit,
  val onClearWriteError: () -> Unit,
  val missedSheetActions: MissedSheetActions,
)
