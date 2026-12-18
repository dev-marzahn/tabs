package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.ui.dose.FractionOption
import dev.marzahn.tabs.ui.dose.splitAmountForEditor
import kotlinx.datetime.LocalDate

internal fun buildEditFormState(
  medication: Medication,
  schedule: Schedule?,
  hasIntakes: Boolean,
  today: LocalDate,
): AddMedicationUiState {
  val initialEntries = if (schedule != null) {
    initialTimeEntriesFor(schedule, medication.form)
  } else {
    listOf(TimeEntryUiState(id = 0))
  }
  val dayPatternMode = when (schedule?.dayPattern) {
    is DayPattern.Weekdays -> DayPatternMode.SomeDays
    is DayPattern.EveryNDays -> DayPatternMode.EveryFewDays
    DayPattern.Daily, null -> DayPatternMode.EveryDay
  }
  val selectedWeekdays = (schedule?.dayPattern as? DayPattern.Weekdays)?.days.orEmpty()
  val intervalDaysText = (schedule?.dayPattern as? DayPattern.EveryNDays)?.intervalDays?.toString().orEmpty()
  val loaded = AddMedicationUiState(
    name = medication.name,
    strength = medication.strength.orEmpty(),
    form = medication.form,
    unit = medication.unit,
    isAsNeeded = medication.isAsNeeded,
    times = initialEntries,
    nextEntryId = (initialEntries.maxOfOrNull { it.id } ?: 0) + 1,
    dayPatternMode = dayPatternMode,
    selectedWeekdays = selectedWeekdays,
    intervalDaysText = intervalDaysText,
    initialStartDate = schedule?.startDate ?: today,
    today = today,
    startDate = schedule?.startDate ?: today,
    endDate = schedule?.endDate,
  )
  return loaded.copy(
    mode = MedicationFormMode.Edit(
      savedMedication = medication,
      savedSchedule = schedule,
      baseline = loaded.snapshot,
      hasIntakes = hasIntakes,
    ),
  )
}

internal fun initialTimeEntriesFor(
  schedule: Schedule,
  form: MedicationForm,
): List<TimeEntryUiState> {
  val mode = amountInputModeFor(form)
  return schedule.times.sortedBy { it.time }.mapIndexed { index, scheduleTime ->
    val (amountText, fraction) = amountToInputFields(scheduleTime.amount, mode)
    TimeEntryUiState(
      id = index,
      time = scheduleTime.time,
      amountText = amountText,
      fraction = fraction,
    )
  }
}

internal fun amountToInputFields(
  amount: Amount,
  mode: AmountInputMode,
): Pair<String, AmountFraction?> = when (mode) {
  AmountInputMode.Fractional -> {
    val parts = splitAmountForEditor(amount, supportsFractions = true)
    parts.wholeText to parts.fraction?.toAmountFraction()
  }
  AmountInputMode.Decimal, AmountInputMode.Whole -> amount.toDecimalString() to null
}

private fun FractionOption.toAmountFraction(): AmountFraction = when (this) {
  FractionOption.Quarter -> AmountFraction.Quarter
  FractionOption.Half -> AmountFraction.Half
  FractionOption.ThreeQuarters -> AmountFraction.ThreeQuarters
}
