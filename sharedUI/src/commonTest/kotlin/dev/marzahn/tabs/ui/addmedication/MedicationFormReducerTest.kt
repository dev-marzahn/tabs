package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.common.AmountFraction
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class MedicationFormReducerTest {

  private val today = LocalDate(2026, 12, 15)

  private fun editState(
    form: MedicationForm,
    unit: String,
    amount: String,
    hasIntakes: Boolean = false,
    dayPattern: DayPattern = DayPattern.Daily,
  ): AddMedicationUiState {
    val medication = Medication(id = 7L, name = "Examplin", strength = "10 mg", form = form, unit = unit)
    val schedule = Schedule(
      id = 3L,
      medicationId = 7L,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse(amount))),
      dayPattern = dayPattern,
      startDate = LocalDate(2026, 12, 1),
      effectiveFrom = Instant.parse("2026-12-01T00:00:00Z"),
    )
    return buildEditFormState(medication, schedule, hasIntakes, today)
  }

  @Test
  fun sameUnitFormChangeKeepsTheAmountTheUserHad() {
    val state = editState(MedicationForm.Tablet, unit = "ml", amount = "1.5")

    val liquid = reduceMedicationFormEvent(state, AddMedicationEvent.FormSelected(MedicationForm.Liquid))

    assertEquals("ml", liquid.unit)
    assertFalse(liquid.unitChangedClearedAmounts)
    assertEquals("1.5", liquid.times.single().amountText)
    assertNull(liquid.times.single().fraction)
  }

  @Test
  fun sameUnitFormChangeWhileAddingKeepsTheAmountTheUserHad() {
    val state = AddMedicationUiState(
      form = MedicationForm.Tablet,
      unit = "ml",
      times = listOf(TimeEntryUiState(id = 0, amountText = "1", fraction = AmountFraction.Half)),
      initialStartDate = today,
    )

    val liquid = reduceMedicationFormEvent(state, AddMedicationEvent.FormSelected(MedicationForm.Liquid))

    assertEquals("1.5", liquid.times.single().amountText)
    assertNull(liquid.times.single().fraction)
  }

  @Test
  fun changingUnitWhileAddingClearsEvenHiddenAmounts() {
    val state = AddMedicationUiState(
      initialStartDate = today,
      form = MedicationForm.Tablet,
      unit = "tablet",
      isAsNeeded = true,
      times = listOf(TimeEntryUiState(id = 0, amountText = "1", fraction = AmountFraction.Half)),
    )
    val changed = reduceMedicationFormEvent(state, AddMedicationEvent.UnitChanged("piece"))
    assertEquals("", changed.times.single().amountText)
    assertNull(changed.times.single().fraction)
  }

  @Test
  fun changedUnitStillClearsEveryAmountBeforeAnyIntake() {
    val state = editState(MedicationForm.Tablet, unit = "tablet", amount = "1.5")

    val liquid = reduceMedicationFormEvent(state, AddMedicationEvent.FormSelected(MedicationForm.Liquid))

    assertTrue(liquid.unitChangedClearedAmounts)
    assertEquals("", liquid.times.single().amountText)
    assertNull(liquid.times.single().fraction)
  }

  @Test
  fun lockedFormCorrectionRoundTripKeepsAValidFraction() {
    val state = editState(MedicationForm.Tablet, unit = "tablet", amount = "1.5", hasIntakes = true)

    val whole = reduceMedicationFormEvent(state, AddMedicationEvent.FormSelected(MedicationForm.Other))
    val back = reduceMedicationFormEvent(whole, AddMedicationEvent.FormSelected(MedicationForm.Capsule))

    assertEquals("tablet", back.unit)
    assertEquals("1", back.times.single().amountText)
    assertEquals(AmountFraction.Half, back.times.single().fraction)
  }

  @Test
  fun lockedFormChangeToWholeUnitsKeepsTheExactAmountForTheUserToCorrect() {
    val state = editState(MedicationForm.Tablet, unit = "tablet", amount = "0.25", hasIntakes = true)

    val whole = reduceMedicationFormEvent(state, AddMedicationEvent.FormSelected(MedicationForm.Other))

    assertEquals("0.25", whole.times.single().amountText)
    assertNull(whole.times.single().fraction)
  }

  @Test
  fun editFormIsCleanUntilSomethingChangesAndCleanAgainWhenChangedBack() {
    val state = editState(MedicationForm.Tablet, unit = "tablet", amount = "1.5")
    assertFalse(state.hasUnsavedChanges)

    val renamed = reduceMedicationFormEvent(state, AddMedicationEvent.NameChanged("Other"))
    assertTrue(renamed.hasUnsavedChanges)
    assertFalse(reduceMedicationFormEvent(renamed, AddMedicationEvent.NameChanged("Examplin")).hasUnsavedChanges)

    val amountChanged = reduceMedicationFormEvent(state, AddMedicationEvent.AmountChanged(0, "2"))
    assertTrue(amountChanged.hasUnsavedChanges)

    val toggledOff = reduceMedicationFormEvent(state, AddMedicationEvent.FractionToggled(0, AmountFraction.Half))
    assertTrue(toggledOff.hasUnsavedChanges)
    assertFalse(
      reduceMedicationFormEvent(toggledOff, AddMedicationEvent.FractionToggled(0, AmountFraction.Half))
        .hasUnsavedChanges,
    )
  }

  @Test
  fun editFormNoticesDayPatternEndDateAndAddedTimeChanges() {
    val state = editState(
      MedicationForm.Tablet,
      unit = "tablet",
      amount = "1",
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.MONDAY)),
    )
    assertFalse(state.hasUnsavedChanges)

    assertTrue(reduceMedicationFormEvent(state, AddMedicationEvent.WeekdayToggled(DayOfWeek.TUESDAY)).hasUnsavedChanges)
    assertTrue(
      reduceMedicationFormEvent(state, AddMedicationEvent.EndDateSelected(LocalDate(2027, 1, 1))).hasUnsavedChanges,
    )
    assertTrue(reduceMedicationFormEvent(state, AddMedicationEvent.AddTime).hasUnsavedChanges)
  }

  @Test
  fun changingOrRemovingOneOfTwoEqualTimesClearsTheErrorOnTheOther() {
    val twice = AddMedicationUiState(
      initialStartDate = today,
      times = List(2) { TimeEntryUiState(id = it, time = LocalTime(8, 0), timeError = TimeError.Duplicate) },
    )

    val changed = reduceMedicationFormEvent(twice, AddMedicationEvent.TimeSelected(0, LocalTime(9, 0)))
    val removed = reduceMedicationFormEvent(twice, AddMedicationEvent.RemoveTime(0))

    assertEquals(listOf(null, null), changed.times.map { it.timeError })
    assertEquals(listOf(null), removed.times.map { it.timeError })
  }

  @Test
  fun changingOrRemovingAnotherTimeKeepsTheErrorOnTwoEqualTimes() {
    val twiceAndAnother = AddMedicationUiState(
      initialStartDate = today,
      times = listOf(
        TimeEntryUiState(id = 0, time = LocalTime(8, 0)),
        TimeEntryUiState(id = 1, time = LocalTime(8, 0), timeError = TimeError.Duplicate),
        TimeEntryUiState(id = 2, time = LocalTime(9, 0)),
      ),
    )

    val changed = reduceMedicationFormEvent(twiceAndAnother, AddMedicationEvent.TimeSelected(2, LocalTime(10, 0)))
    val removed = reduceMedicationFormEvent(twiceAndAnother, AddMedicationEvent.RemoveTime(2))

    assertEquals(listOf(null, TimeError.Duplicate, null), changed.times.map { it.timeError })
    assertEquals(listOf(null, TimeError.Duplicate), removed.times.map { it.timeError })
  }

  @Test
  fun addFormIsDirtyOnlyWhenSomethingWasEntered() {
    val blank = AddMedicationUiState(initialStartDate = today)
    assertFalse(blank.hasUnsavedChanges)

    assertTrue(reduceMedicationFormEvent(blank, AddMedicationEvent.NameChanged("A")).hasUnsavedChanges)
    assertTrue(reduceMedicationFormEvent(blank, AddMedicationEvent.AddTime).hasUnsavedChanges)
    assertTrue(reduceMedicationFormEvent(blank, AddMedicationEvent.ScheduleKindSelected(true)).hasUnsavedChanges)
    assertFalse(
      reduceMedicationFormEvent(
        reduceMedicationFormEvent(blank, AddMedicationEvent.AddTime),
        AddMedicationEvent.RemoveTime(1),
      ).hasUnsavedChanges,
    )
  }
}
