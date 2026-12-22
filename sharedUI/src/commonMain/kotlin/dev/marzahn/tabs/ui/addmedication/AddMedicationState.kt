package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.stock.StockLevel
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

enum class EndDateError {
  BeforeStartDate,
  BeforeToday,
}

enum class EditMedicationPendingAction {
  Archive,
  Delete,
}

sealed interface MedicationFormMode {
  data object Add : MedicationFormMode

  data class Edit(
    val savedMedication: Medication,
    val savedSchedule: Schedule?,
    val baseline: FormSnapshot,
    val hasIntakes: Boolean,
    val stockLevel: StockLevel? = null,
    val unitChangedClearedAmounts: Boolean = false,
    val pendingAction: EditMedicationPendingAction? = null,
  ) : MedicationFormMode
}

sealed interface EditMedicationUiState {
  data object Loading : EditMedicationUiState
  data object Error : EditMedicationUiState
  data class Ready(val form: AddMedicationUiState) : EditMedicationUiState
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

data class TimeEntrySnapshot(
  val time: LocalTime?,
  val amountText: String,
  val fraction: AmountFraction?,
)

data class FormSnapshot(
  val name: String,
  val strength: String,
  val form: MedicationForm?,
  val unit: String,
  val isAsNeeded: Boolean,
  val times: List<TimeEntrySnapshot>,
  val dayPatternMode: DayPatternMode,
  val selectedWeekdays: Set<DayOfWeek>,
  val intervalDaysText: String,
  val startDate: LocalDate,
  val endDate: LocalDate?,
) {
  companion object {
    fun blank(startDate: LocalDate): FormSnapshot = FormSnapshot(
      name = "",
      strength = "",
      form = null,
      unit = "",
      isAsNeeded = false,
      times = listOf(TimeEntrySnapshot(time = null, amountText = "", fraction = null)),
      dayPatternMode = DayPatternMode.EveryDay,
      selectedWeekdays = emptySet(),
      intervalDaysText = "",
      startDate = startDate,
      endDate = null,
    )
  }
}

data class AddMedicationUiState(
  val mode: MedicationFormMode = MedicationFormMode.Add,
  val name: String = "",
  val strength: String = "",
  val form: MedicationForm? = null,
  val unit: String = "",
  val isAsNeeded: Boolean = false,
  val times: List<TimeEntryUiState> = listOf(TimeEntryUiState(id = 0)),
  val nextEntryId: Int = 1,
  val dayPatternMode: DayPatternMode = DayPatternMode.EveryDay,
  val selectedWeekdays: Set<DayOfWeek> = emptySet(),
  val intervalDaysText: String = "",
  val initialStartDate: LocalDate,
  val today: LocalDate = initialStartDate,
  val startDate: LocalDate = initialStartDate,
  val endDate: LocalDate? = null,
  val nameError: Boolean = false,
  val formError: Boolean = false,
  val unitError: Boolean = false,
  val weekdaysError: Boolean = false,
  val intervalDaysError: Boolean = false,
  val endDateError: EndDateError? = null,
  val focusRequest: FormFocusRequest? = null,
  val showDiscardDialog: Boolean = false,
  val isSaving: Boolean = false,
) {
  val isEditMode: Boolean
    get() = mode is MedicationFormMode.Edit

  val isUnitLocked: Boolean
    get() = (mode as? MedicationFormMode.Edit)?.hasIntakes == true

  val isStartDateLocked: Boolean
    get() = (mode as? MedicationFormMode.Edit)?.savedSchedule?.let { it.startDate <= today } == true

  val canDelete: Boolean
    get() = (mode as? MedicationFormMode.Edit)?.hasIntakes == false

  val unitChangedClearedAmounts: Boolean
    get() = (mode as? MedicationFormMode.Edit)?.unitChangedClearedAmounts == true

  val isUnitChanged: Boolean
    get() = mode is MedicationFormMode.Edit && unit.trim() != mode.savedMedication.unit

  val pendingAction: EditMedicationPendingAction?
    get() = (mode as? MedicationFormMode.Edit)?.pendingAction

  val amountInputMode: AmountInputMode
    get() = amountInputModeFor(form)

  val snapshot: FormSnapshot
    get() = FormSnapshot(
      name = name,
      strength = strength,
      form = form,
      unit = unit,
      isAsNeeded = isAsNeeded,
      times = times.map { TimeEntrySnapshot(it.time, it.amountText, it.fraction) },
      dayPatternMode = dayPatternMode,
      selectedWeekdays = if (dayPatternMode == DayPatternMode.SomeDays) selectedWeekdays else emptySet(),
      intervalDaysText = if (dayPatternMode == DayPatternMode.EveryFewDays) intervalDaysText else "",
      startDate = startDate,
      endDate = endDate,
    )

  val hasUnsavedChanges: Boolean
    get() = snapshot != baseline

  val interceptsSystemBack: Boolean
    get() = isSaving || (hasUnsavedChanges && !showDiscardDialog && pendingAction == null)

  private val baseline: FormSnapshot
    get() = when (mode) {
      MedicationFormMode.Add -> FormSnapshot.blank(initialStartDate)
      is MedicationFormMode.Edit -> mode.baseline
    }
}

sealed interface AddMedicationEvent {
  data class NameChanged(val value: String) : MedicationFieldEvent
  data class StrengthChanged(val value: String) : MedicationFieldEvent
  data class FormSelected(val form: MedicationForm) : MedicationFieldEvent
  data class UnitChanged(val value: String) : MedicationFieldEvent
  data class ScheduleKindSelected(val isAsNeeded: Boolean) : MedicationFieldEvent
  data class TimeSelected(val entryId: Int, val time: LocalTime) : ScheduleFieldEvent
  data class AmountChanged(val entryId: Int, val value: String) : ScheduleFieldEvent
  data class FractionToggled(val entryId: Int, val fraction: AmountFraction) : ScheduleFieldEvent
  data object AddTime : ScheduleFieldEvent
  data class RemoveTime(val entryId: Int) : ScheduleFieldEvent
  data class DayPatternSelected(val mode: DayPatternMode) : ScheduleFieldEvent
  data class WeekdayToggled(val day: DayOfWeek) : ScheduleFieldEvent
  data class IntervalDaysChanged(val value: String) : ScheduleFieldEvent
  data class StartDateSelected(val date: LocalDate) : ScheduleDateEvent
  data class EndDateSelected(val date: LocalDate) : ScheduleDateEvent
  data object ClearEndDate : ScheduleDateEvent
  data object FocusHandled : MedicationFormEvent
  data object Save : MedicationScreenEvent
  data object RequestClose : MedicationScreenEvent
  data object DismissDiscard : MedicationScreenEvent
  data object ConfirmDiscard : MedicationScreenEvent
  data object RequestArchive : MedicationLifecycleEvent
  data object ConfirmArchive : MedicationLifecycleEvent
  data object RequestDelete : MedicationLifecycleEvent
  data object ConfirmDelete : MedicationLifecycleEvent
  data object DismissActionDialog : MedicationLifecycleEvent
  data object OpenStock : MedicationLifecycleEvent
}

sealed interface MedicationFormEvent : AddMedicationEvent

sealed interface MedicationFieldEvent : MedicationFormEvent

sealed interface ScheduleFieldEvent : MedicationFormEvent

sealed interface ScheduleDateEvent : MedicationFormEvent

sealed interface MedicationScreenEvent : AddMedicationEvent

sealed interface MedicationLifecycleEvent : AddMedicationEvent

sealed interface AddMedicationEffect {
  data object Saved : AddMedicationEffect
  data object Dismissed : AddMedicationEffect
  data object SaveFailed : AddMedicationEffect
}

sealed interface EditMedicationEffect {
  data object Finished : EditMedicationEffect
  data object Dismissed : EditMedicationEffect
  data object SaveFailed : EditMedicationEffect
  data object SetStock : EditMedicationEffect
  data object ShowStock : EditMedicationEffect
}

internal sealed interface ActivePicker {
  data class Time(val entryId: Int) : ActivePicker
  data object StartDate : ActivePicker
  data object EndDate : ActivePicker
}

internal fun amountInputModeFor(form: MedicationForm?): AmountInputMode = when {
  form?.usesVulgarFractions == true -> AmountInputMode.Fractional
  form == MedicationForm.Liquid -> AmountInputMode.Decimal
  else -> AmountInputMode.Whole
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
