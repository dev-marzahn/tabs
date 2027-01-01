package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.ScheduleEditData
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.common.parseAmount
import kotlinx.datetime.LocalTime

private const val MIN_INTERVAL_DAYS = 2
private const val MAX_INTERVAL_DIGITS = 3

typealias ValidatedSchedule = ScheduleEditData

data class ValidatedAddMedication(
  val medication: Medication,
  val schedule: ValidatedSchedule?,
)

data class AddMedicationValidationResult(
  val updatedState: AddMedicationUiState,
  val firstError: FormErrorTarget?,
  val validated: ValidatedAddMedication?,
)

private data class ValidatedTimeEntries(
  val updatedEntries: List<TimeEntryUiState>,
  val scheduleTimes: List<ScheduleTime>,
  val firstError: FormErrorTarget?,
)

fun filterIntervalDaysInput(raw: String): String =
  raw.filter { it in '0'..'9' }.take(MAX_INTERVAL_DIGITS)

fun validateAddMedicationForm(state: AddMedicationUiState): AddMedicationValidationResult {
  val nameError = state.name.trim().isEmpty()
  val formError = state.form == null
  val unitError = state.unit.trim().isEmpty()
  if (state.isAsNeeded) {
    return validateAsNeededForm(state, nameError, formError, unitError)
  }
  val timeValidation = validateTimeEntries(state.times, state.amountInputMode)
  val weekdaysError =
    state.dayPatternMode == DayPatternMode.SomeDays && state.selectedWeekdays.isEmpty()
  val parsedInterval = state.intervalDaysText.toIntOrNull()
  val intervalDaysError =
    state.dayPatternMode == DayPatternMode.EveryFewDays &&
      (parsedInterval == null || parsedInterval < MIN_INTERVAL_DAYS)
  val endDateError = when {
    state.endDate == null -> null
    state.isEditMode && state.endDate < state.today -> EndDateError.BeforeToday
    state.endDate < state.startDate -> EndDateError.BeforeStartDate
    else -> null
  }

  val updatedState = state.copy(
    times = timeValidation.updatedEntries,
    nameError = nameError,
    formError = formError,
    unitError = unitError,
    weekdaysError = weekdaysError,
    intervalDaysError = intervalDaysError,
    endDateError = endDateError,
  )
  val firstError = firstValidationError(updatedState, timeValidation.firstError)
  val validated = if (firstError == null) {
    buildValidatedScheduledMedication(state, timeValidation.scheduleTimes, parsedInterval)
  } else {
    null
  }
  return AddMedicationValidationResult(
    updatedState = updatedState,
    firstError = firstError,
    validated = validated,
  )
}

private fun validateAsNeededForm(
  state: AddMedicationUiState,
  nameError: Boolean,
  formError: Boolean,
  unitError: Boolean,
): AddMedicationValidationResult {
  val updatedState = state.copy(
    nameError = nameError,
    formError = formError,
    unitError = unitError,
    weekdaysError = false,
    intervalDaysError = false,
    endDateError = null,
  )
  val firstError = firstValidationError(updatedState, firstTimeError = null)
  val validated = if (firstError == null) {
    ValidatedAddMedication(
      medication = buildValidatedMedication(state),
      schedule = null,
    )
  } else {
    null
  }
  return AddMedicationValidationResult(
    updatedState = updatedState,
    firstError = firstError,
    validated = validated,
  )
}

private fun validateTimeEntries(
  entries: List<TimeEntryUiState>,
  mode: AmountInputMode,
): ValidatedTimeEntries {
  val seenTimes = mutableSetOf<LocalTime>()
  val scheduleTimes = mutableListOf<ScheduleTime>()
  var firstError: FormErrorTarget? = null
  val updatedEntries = entries.map { entry ->
    val timeError = when {
      entry.time == null -> TimeError.Missing
      !seenTimes.add(entry.time) -> TimeError.Duplicate
      else -> null
    }
    val parsedAmount = parseAmount(entry.amountText, entry.fraction, mode)
    val amountError = parsedAmount == null
    if (firstError == null) {
      firstError = when {
        timeError != null -> FormErrorTarget.Time(entry.id)
        amountError -> FormErrorTarget.Amount(entry.id)
        else -> null
      }
    }
    if (timeError == null && parsedAmount != null && entry.time != null) {
      scheduleTimes += ScheduleTime(time = entry.time, amount = parsedAmount)
    }
    entry.copy(timeError = timeError, amountError = amountError)
  }
  return ValidatedTimeEntries(updatedEntries, scheduleTimes, firstError)
}

internal fun AddMedicationUiState.withoutSettledDuplicateErrors(): AddMedicationUiState {
  val earlierTimes = mutableSetOf<LocalTime?>()
  return copy(
    times = times.map { entry ->
      val isFirstAtItsTime = earlierTimes.add(entry.time)
      if (isFirstAtItsTime && entry.timeError == TimeError.Duplicate) entry.copy(timeError = null) else entry
    },
  )
}

private fun firstValidationError(
  state: AddMedicationUiState,
  firstTimeError: FormErrorTarget?,
): FormErrorTarget? = when {
  state.nameError -> FormErrorTarget.Name
  state.formError -> FormErrorTarget.Form
  state.unitError -> FormErrorTarget.Unit
  firstTimeError != null -> firstTimeError
  state.weekdaysError -> FormErrorTarget.Weekdays
  state.intervalDaysError -> FormErrorTarget.IntervalDays
  state.endDateError != null -> FormErrorTarget.EndDate
  else -> null
}

private fun buildValidatedScheduledMedication(
  state: AddMedicationUiState,
  scheduleTimes: List<ScheduleTime>,
  parsedInterval: Int?,
): ValidatedAddMedication {
  val dayPattern = when (state.dayPatternMode) {
    DayPatternMode.EveryDay -> DayPattern.Daily
    DayPatternMode.SomeDays -> DayPattern.Weekdays(state.selectedWeekdays)
    DayPatternMode.EveryFewDays -> DayPattern.EveryNDays(checkNotNull(parsedInterval))
  }
  return ValidatedAddMedication(
    medication = buildValidatedMedication(state),
    schedule = ValidatedSchedule(
      times = scheduleTimes,
      dayPattern = dayPattern,
      startDate = state.startDate,
      endDate = state.endDate,
    ),
  )
}

private fun buildValidatedMedication(state: AddMedicationUiState): Medication = Medication(
  name = state.name.trim(),
  strength = state.strength.trim().ifEmpty { null },
  form = checkNotNull(state.form),
  unit = state.unit.trim(),
  isAsNeeded = state.isAsNeeded,
)
