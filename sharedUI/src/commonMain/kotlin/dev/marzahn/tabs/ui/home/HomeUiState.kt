package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

data class HomeNotices(
  val notificationsOff: Boolean = false,
  val exactAlarmsOff: Boolean = false,
) {
  val anyVisible: Boolean
    get() = notificationsOff || exactAlarmsOff
}

sealed interface HomeDoseState {
  data object Coming : HomeDoseState
  data object Due : HomeDoseState
  data class Taken(val takenAt: LocalTime) : HomeDoseState
  data object Skipped : HomeDoseState
}

data class HomeDoseItem(
  val dose: Dose,
  val state: HomeDoseState,
  val isYesterday: Boolean,
)

data class HomeDoseGroup(
  val key: String,
  val dueAt: LocalDateTime,
  val isYesterday: Boolean,
  val hasDueDose: Boolean,
  val doses: List<HomeDoseItem>,
)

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
)

sealed interface HomeBody {
  data object Empty : HomeBody
  data class Schedule(
    val groups: List<HomeDoseGroup>,
    val nextMedications: List<NextMedicationDose>,
    val showNoDosesToday: Boolean,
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
