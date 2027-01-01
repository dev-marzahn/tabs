package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.common.amountInputModeFor
import dev.marzahn.tabs.ui.common.amountToInputFields
import dev.marzahn.tabs.ui.common.parseAmount

internal fun reduceMedicationFormEvent(
  state: AddMedicationUiState,
  event: MedicationFormEvent,
): AddMedicationUiState = when (event) {
  is MedicationFieldEvent -> reduceMedicationFieldEvent(state, event)
  is ScheduleFieldEvent -> reduceScheduleFieldEvent(state, event)
  is ScheduleDateEvent -> reduceScheduleDateEvent(state, event)
  AddMedicationEvent.FocusHandled -> state.copy(focusRequest = null)
}

private fun reduceMedicationFieldEvent(
  state: AddMedicationUiState,
  event: MedicationFieldEvent,
): AddMedicationUiState = when (event) {
  is AddMedicationEvent.NameChanged -> state.copy(name = event.value, nameError = false)
  is AddMedicationEvent.StrengthChanged -> state.copy(strength = event.value)
  is AddMedicationEvent.FormSelected -> applyFormSelection(state, event.form)
  is AddMedicationEvent.UnitChanged -> applyUnitChange(state, event.value)
  is AddMedicationEvent.ScheduleKindSelected ->
    if (state.isEditMode) state else state.copy(isAsNeeded = event.isAsNeeded)
}

private fun reduceScheduleFieldEvent(
  state: AddMedicationUiState,
  event: ScheduleFieldEvent,
): AddMedicationUiState = when (event) {
  is AddMedicationEvent.TimeSelected -> updateTimeEntry(state, event.entryId) {
    it.copy(time = event.time, timeError = null)
  }.withoutSettledDuplicateErrors()
  is AddMedicationEvent.AmountChanged -> updateTimeEntry(state, event.entryId) {
    it.copy(amountText = event.value, amountError = false)
  }
  is AddMedicationEvent.FractionToggled -> updateTimeEntry(state, event.entryId) {
    val nextFraction = if (it.fraction == event.fraction) null else event.fraction
    it.copy(fraction = nextFraction, amountError = false)
  }
  AddMedicationEvent.AddTime -> state.copy(
    times = state.times + TimeEntryUiState(id = state.nextEntryId),
    nextEntryId = state.nextEntryId + 1,
  )
  is AddMedicationEvent.RemoveTime -> removeTimeEntry(state, event.entryId).withoutSettledDuplicateErrors()
  is AddMedicationEvent.DayPatternSelected -> state.copy(
    dayPatternMode = event.mode,
    weekdaysError = false,
    intervalDaysError = false,
  )
  is AddMedicationEvent.WeekdayToggled -> state.copy(
    selectedWeekdays = if (event.day in state.selectedWeekdays) {
      state.selectedWeekdays - event.day
    } else {
      state.selectedWeekdays + event.day
    },
    weekdaysError = false,
  )
  is AddMedicationEvent.IntervalDaysChanged -> state.copy(
    intervalDaysText = filterIntervalDaysInput(event.value),
    intervalDaysError = false,
  )
}

private fun reduceScheduleDateEvent(
  state: AddMedicationUiState,
  event: ScheduleDateEvent,
): AddMedicationUiState = when (event) {
  is AddMedicationEvent.StartDateSelected ->
    if (state.isStartDateLocked) state else state.copy(startDate = event.date, endDateError = null)
  is AddMedicationEvent.EndDateSelected -> state.copy(endDate = event.date, endDateError = null)
  AddMedicationEvent.ClearEndDate -> state.copy(endDate = null, endDateError = null)
}

private fun applyFormSelection(
  state: AddMedicationUiState,
  form: MedicationForm,
): AddMedicationUiState {
  val withForm = state.copy(
    form = form,
    formError = false,
    times = convertEntriesForNewInputMode(state.times, state.amountInputMode, amountInputModeFor(form)),
  )
  return applyUnitChange(withForm, form.defaultUnit.orEmpty())
}

private fun applyUnitChange(
  state: AddMedicationUiState,
  newUnit: String,
): AddMedicationUiState {
  if (state.isUnitLocked) return state
  val editMode = state.mode as? MedicationFormMode.Edit
  val withUnit = state.copy(unit = newUnit, unitError = false)
  return if (newUnit.trim() == state.unit.trim()) {
    withUnit
  } else {
    withUnit.copy(
      mode = editMode?.copy(unitChangedClearedAmounts = !state.isAsNeeded) ?: state.mode,
      times = clearEntryAmounts(state.times),
    )
  }
}

private fun clearEntryAmounts(entries: List<TimeEntryUiState>): List<TimeEntryUiState> =
  entries.map { it.copy(amountText = "", fraction = null, amountError = false) }

private fun convertEntriesForNewInputMode(
  entries: List<TimeEntryUiState>,
  oldMode: AmountInputMode,
  newMode: AmountInputMode,
): List<TimeEntryUiState> {
  if (oldMode == newMode) return entries
  return entries.map { entry ->
    val amount = amountBeingConverted(entry, oldMode)
    when {
      amount != null -> {
        val (text, fraction) = amountToInputFields(amount, newMode)
        entry.copy(amountText = text, fraction = fraction)
      }
      newMode != AmountInputMode.Fractional -> entry.copy(fraction = null)
      else -> entry
    }
  }
}

private fun amountBeingConverted(entry: TimeEntryUiState, mode: AmountInputMode): Amount? =
  parseAmount(entry.amountText, entry.fraction, mode)
    ?: parseAmount(entry.amountText, null, AmountInputMode.Decimal).takeIf { entry.fraction == null }

private fun removeTimeEntry(state: AddMedicationUiState, entryId: Int): AddMedicationUiState =
  if (state.times.size <= 1) state else state.copy(times = state.times.filterNot { it.id == entryId })

private fun updateTimeEntry(
  state: AddMedicationUiState,
  entryId: Int,
  transform: (TimeEntryUiState) -> TimeEntryUiState,
): AddMedicationUiState = state.copy(
  times = state.times.map { if (it.id == entryId) transform(it) else it },
)
