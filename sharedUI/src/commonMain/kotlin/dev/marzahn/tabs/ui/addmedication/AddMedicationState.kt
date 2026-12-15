package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

enum class AmountFraction(
  val scale: Int,
  val wholeMultiplier: Long,
  val fractionUnits: Long,
) {
  Quarter(scale = 2, wholeMultiplier = 100L, fractionUnits = 25L),
  Half(scale = 1, wholeMultiplier = 10L, fractionUnits = 5L),
  ThreeQuarters(scale = 2, wholeMultiplier = 100L, fractionUnits = 75L),
}

enum class AmountInputMode {
  Fractional,
  Decimal,
  Whole,
}

enum class DayPatternMode {
  EveryDay,
  SomeDays,
  EveryFewDays,
}

enum class TimeError {
  Missing,
  Duplicate,
}

sealed interface FormErrorTarget {
  data object Name : FormErrorTarget
  data object Form : FormErrorTarget
  data object Unit : FormErrorTarget
  data class Time(val entryId: Int) : FormErrorTarget
  data class Amount(val entryId: Int) : FormErrorTarget
  data object Weekdays : FormErrorTarget
  data object IntervalDays : FormErrorTarget
  data object EndDate : FormErrorTarget
}

data class FormFocusRequest(
  val target: FormErrorTarget,
  val requestId: Int,
)

data class TimeEntryUiState(
  val id: Int,
  val time: LocalTime? = null,
  val amountText: String = "",
  val fraction: AmountFraction? = null,
  val timeError: TimeError? = null,
  val amountError: Boolean = false,
)

data class AddMedicationUiState(
  val name: String = "",
  val strength: String = "",
  val form: MedicationForm? = null,
  val unit: String = "",
  val times: List<TimeEntryUiState> = listOf(TimeEntryUiState(id = 0)),
  val dayPatternMode: DayPatternMode = DayPatternMode.EveryDay,
  val selectedWeekdays: Set<DayOfWeek> = emptySet(),
  val intervalDaysText: String = "",
  val initialStartDate: LocalDate,
  val startDate: LocalDate = initialStartDate,
  val endDate: LocalDate? = null,
  val nameError: Boolean = false,
  val formError: Boolean = false,
  val unitError: Boolean = false,
  val weekdaysError: Boolean = false,
  val intervalDaysError: Boolean = false,
  val endDateError: Boolean = false,
  val focusRequest: FormFocusRequest? = null,
  val showDiscardDialog: Boolean = false,
  val isSaving: Boolean = false,
) {
  val amountInputMode: AmountInputMode
    get() = when {
      form?.usesVulgarFractions == true -> AmountInputMode.Fractional
      form == MedicationForm.Liquid -> AmountInputMode.Decimal
      else -> AmountInputMode.Whole
    }

  val hasUnsavedChanges: Boolean
    get() = name.isNotBlank() ||
      strength.isNotBlank() ||
      form != null ||
      unit.isNotBlank() ||
      times.size > 1 ||
      times.any { it.time != null || it.amountText.isNotBlank() || it.fraction != null } ||
      dayPatternMode != DayPatternMode.EveryDay ||
      selectedWeekdays.isNotEmpty() ||
      intervalDaysText.isNotBlank() ||
      startDate != initialStartDate ||
      endDate != null

  val interceptsSystemBack: Boolean
    get() = isSaving || (hasUnsavedChanges && !showDiscardDialog)
}

sealed interface AddMedicationEvent {
  data class NameChanged(val value: String) : AddMedicationEvent
  data class StrengthChanged(val value: String) : AddMedicationEvent
  data class FormSelected(val form: MedicationForm) : AddMedicationEvent
  data class UnitChanged(val value: String) : AddMedicationEvent
  data class TimeSelected(val entryId: Int, val time: LocalTime) : AddMedicationEvent
  data class AmountChanged(val entryId: Int, val value: String) : AddMedicationEvent
  data class FractionToggled(val entryId: Int, val fraction: AmountFraction) : AddMedicationEvent
  data object AddTime : AddMedicationEvent
  data class RemoveTime(val entryId: Int) : AddMedicationEvent
  data class DayPatternSelected(val mode: DayPatternMode) : AddMedicationEvent
  data class WeekdayToggled(val day: DayOfWeek) : AddMedicationEvent
  data class IntervalDaysChanged(val value: String) : AddMedicationEvent
  data class StartDateSelected(val date: LocalDate) : AddMedicationEvent
  data class EndDateSelected(val date: LocalDate) : AddMedicationEvent
  data object ClearEndDate : AddMedicationEvent
  data object Save : AddMedicationEvent
  data object RequestClose : AddMedicationEvent
  data object DismissDiscard : AddMedicationEvent
  data object ConfirmDiscard : AddMedicationEvent
  data object FocusHandled : AddMedicationEvent
}

sealed interface AddMedicationEffect {
  data object Saved : AddMedicationEffect
  data object Dismissed : AddMedicationEffect
  data object SaveFailed : AddMedicationEffect
}

internal val WeekdaysMondayFirst: List<DayOfWeek> = listOf(
  DayOfWeek.MONDAY,
  DayOfWeek.TUESDAY,
  DayOfWeek.WEDNESDAY,
  DayOfWeek.THURSDAY,
  DayOfWeek.FRIDAY,
  DayOfWeek.SATURDAY,
  DayOfWeek.SUNDAY,
)
