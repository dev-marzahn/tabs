package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.snooze.SnoozeOffer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

data class HomeNotices(
  val restoredDataFrom: LocalDateTime? = null,
  val notificationsOff: Boolean = false,
  val exactAlarmsOff: Boolean = false,
) {
  val anyVisible: Boolean
    get() = this != HomeNotices()
}

data class HomeDoseItem(
  val dose: Dose,
  val state: DoseDisplayState,
  val isYesterday: Boolean,
)

data class HomeUnscheduledItem(
  val intake: Intake.Taken,
  val medication: Medication,
  val takenAt: LocalDateTime,
)

data class HomeDoseGroup(
  val key: String,
  val dueAt: LocalDateTime,
  val isYesterday: Boolean,
  val hasDueDose: Boolean,
  val doses: List<HomeDoseItem>,
  val unscheduledIntakes: List<HomeUnscheduledItem> = emptyList(),
) {
  val rowCount: Int
    get() = doses.size + unscheduledIntakes.size
}

data class NextMedicationDose(
  val medication: Medication,
  val amount: Amount,
  val dueAt: LocalDateTime,
  val fireAt: Instant,
)

data class DoseSheetState(
  val item: HomeDoseItem,
  val selectedDate: LocalDate,
  val selectedTakenAt: LocalTime,
  val isNow: Boolean,
  val isLaterThanNow: Boolean,
  val canPickYesterday: Boolean,
  val yesterdayDate: LocalDate,
  val todayDate: LocalDate,
  val snooze: SnoozeOffer?,
)

internal data class DoseAnswerActions(
  val onTake: () -> Unit,
  val onSkip: () -> Unit,
  val onClearAnswer: () -> Unit,
)

sealed interface HomeBody {
  data object Empty : HomeBody
  data object AllArchived : HomeBody
  data class Schedule(
    val groups: List<HomeDoseGroup>,
    val asNeededMedications: List<Medication>,
    val nextMedications: List<NextMedicationDose>,
    val showNoDosesToday: Boolean,
    val lowStocks: List<LowStock>,
  ) : HomeBody
}

sealed interface HomeUiState {
  data object Loading : HomeUiState
  data object Error : HomeUiState
  data class Content(
    val today: LocalDate,
    val notices: HomeNotices,
    val body: HomeBody,
    val doseSheet: DoseSheetState? = null,
    val writeErrorId: Int? = null,
  ) : HomeUiState
}
