package dev.marzahn.tabs.ui.addmedication

import androidx.compose.material3.SnackbarResult
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.ReminderSnackbarPrompt
import dev.marzahn.tabs.ui.common.amountToInputFields
import dev.marzahn.tabs.ui.common.parseAmount
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AddMedicationValidationAndFormattingTest {

  private val today = LocalDate(2026, 12, 15)

  @Test
  fun parsesFractionalAmountsExactlyForTabletsAndCapsules() {
    assertEquals(
      Amount.parse("0.25"),
      parseAmount("", AmountFraction.Quarter, AmountInputMode.Fractional),
    )
    assertEquals(
      Amount.parse("0.5"),
      parseAmount("", AmountFraction.Half, AmountInputMode.Fractional),
    )
    assertEquals(
      Amount.parse("0.75"),
      parseAmount("0", AmountFraction.ThreeQuarters, AmountInputMode.Fractional),
    )
    assertEquals(
      Amount.parse("1.25"),
      parseAmount("1", AmountFraction.Quarter, AmountInputMode.Fractional),
    )
    assertEquals(
      Amount.parse("2.75"),
      parseAmount("2", AmountFraction.ThreeQuarters, AmountInputMode.Fractional),
    )
    assertEquals(
      Amount.parse("2"),
      parseAmount("2", null, AmountInputMode.Fractional),
    )
    assertNull(parseAmount("", null, AmountInputMode.Fractional))
    assertNull(parseAmount("0", null, AmountInputMode.Fractional))
    assertNull(parseAmount("1.5", null, AmountInputMode.Fractional))
    assertNull(parseAmount("1a2.5", null, AmountInputMode.Fractional))
    assertNull(parseAmount("9999999999999999", AmountFraction.Quarter, AmountInputMode.Fractional))
    assertNull(parseAmount("9999999999999999", null, AmountInputMode.Fractional))
  }

  @Test
  fun parsesLiquidDecimalAmountsToTwoDecimalPlacesAndRejectsInvalidValues() {
    assertEquals(Amount.parse("2.5"), parseAmount("2.5", null, AmountInputMode.Decimal))
    assertEquals(Amount.parse("0.25"), parseAmount("0.25", null, AmountInputMode.Decimal))
    assertEquals(Amount.parse("0.5"), parseAmount(".5", null, AmountInputMode.Decimal))
    assertEquals(Amount.parse("10"), parseAmount("10", null, AmountInputMode.Decimal))
    assertNull(parseAmount("1.255", null, AmountInputMode.Decimal))
    assertNull(parseAmount("1,5", null, AmountInputMode.Decimal))
    assertNull(parseAmount("0", null, AmountInputMode.Decimal))
    assertNull(parseAmount("0.00", null, AmountInputMode.Decimal))
    assertNull(parseAmount("2.", null, AmountInputMode.Decimal))
    assertNull(parseAmount("", null, AmountInputMode.Decimal))
  }

  @Test
  fun parsesWholeAmountsForOtherFormsAndRejectsFractionsOrZero() {
    assertEquals(Amount.parse("1"), parseAmount("1", null, AmountInputMode.Whole))
    assertEquals(Amount.parse("12"), parseAmount("12", null, AmountInputMode.Whole))
    assertNull(parseAmount("0", null, AmountInputMode.Whole))
    assertNull(parseAmount("1.5", null, AmountInputMode.Whole))
    assertNull(parseAmount("1a2", null, AmountInputMode.Whole))
    assertNull(parseAmount("", null, AmountInputMode.Whole))
  }

  @Test
  fun filtersIntervalDaysInputToDigitsUpToThreeChars() {
    assertEquals("30", filterIntervalDaysInput("3a0"))
    assertEquals("123", filterIntervalDaysInput("1234"))
  }

  @Test
  fun validatesEmptyFormAndPointsToNameFirst() {
    val result = validateAddMedicationForm(AddMedicationUiState(initialStartDate = today))

    assertNull(result.validated)
    assertEquals(FormErrorTarget.Name, result.firstError)
    assertTrue(result.updatedState.nameError)
    assertTrue(result.updatedState.formError)
    assertTrue(result.updatedState.unitError)
    assertEquals(TimeError.Missing, result.updatedState.times.single().timeError)
    assertTrue(result.updatedState.times.single().amountError)
    assertFalse(result.updatedState.weekdaysError)
    assertFalse(result.updatedState.intervalDaysError)
    assertNull(result.updatedState.endDateError)
  }

  @Test
  fun validatesDuplicateTimesWeekdaysIntervalAndEndDateBeforeStartDate() {
    val state = AddMedicationUiState(
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      times = listOf(
        TimeEntryUiState(id = 0, time = LocalTime(8, 0), amountText = "1"),
        TimeEntryUiState(id = 1, time = LocalTime(8, 0), amountText = "", fraction = AmountFraction.Half),
      ),
      dayPatternMode = DayPatternMode.SomeDays,
      selectedWeekdays = emptySet(),
      initialStartDate = today,
      startDate = today,
      endDate = LocalDate(2026, 12, 14),
    )

    val result = validateAddMedicationForm(state)

    assertNull(result.validated)
    assertEquals(FormErrorTarget.Time(1), result.firstError)
    assertNull(result.updatedState.times[0].timeError)
    assertEquals(TimeError.Duplicate, result.updatedState.times[1].timeError)
    assertFalse(result.updatedState.times[1].amountError)
    assertTrue(result.updatedState.weekdaysError)
    assertEquals(EndDateError.BeforeStartDate, result.updatedState.endDateError)
  }

  @Test
  fun validatesIntervalMustBeAtLeastTwo() {
    val state = AddMedicationUiState(
      name = "Sampline",
      form = MedicationForm.Liquid,
      unit = "ml",
      times = listOf(TimeEntryUiState(id = 0, time = LocalTime(9, 0), amountText = "2.5")),
      dayPatternMode = DayPatternMode.EveryFewDays,
      intervalDaysText = "1",
      initialStartDate = today,
    )

    val result = validateAddMedicationForm(state)

    assertNull(result.validated)
    assertEquals(FormErrorTarget.IntervalDays, result.firstError)
    assertTrue(result.updatedState.intervalDaysError)
  }

  @Test
  fun validatesCompleteFormWithExactValues() {
    val state = AddMedicationUiState(
      name = "  Examplin  ",
      strength = "   ",
      form = MedicationForm.Tablet,
      unit = " tablet ",
      times = listOf(
        TimeEntryUiState(id = 0, time = LocalTime(8, 0), amountText = "1"),
        TimeEntryUiState(id = 1, time = LocalTime(21, 0), amountText = "", fraction = AmountFraction.Half),
      ),
      dayPatternMode = DayPatternMode.SomeDays,
      selectedWeekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
      initialStartDate = today,
      startDate = today,
      endDate = LocalDate(2027, 1, 15),
    )

    val result = validateAddMedicationForm(state)
    val validated = assertNotNull(result.validated)
    val schedule = assertNotNull(validated.schedule)

    assertNull(result.firstError)
    assertEquals("Examplin", validated.medication.name)
    assertNull(validated.medication.strength)
    assertEquals(MedicationForm.Tablet, validated.medication.form)
    assertEquals("tablet", validated.medication.unit)
    assertFalse(validated.medication.isAsNeeded)
    assertEquals(Amount.parse("1"), schedule.times[0].amount)
    assertEquals(Amount.parse("0.5"), schedule.times[1].amount)
    assertEquals(
      DayPattern.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
      schedule.dayPattern,
    )
    assertEquals(today, schedule.startDate)
    assertEquals(LocalDate(2027, 1, 15), schedule.endDate)
  }

  @Test
  fun validatesAsNeededFormWithoutRequiringScheduleDaysOrDates() {
    val state = AddMedicationUiState(
      name = "Samplex",
      strength = "200 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      isAsNeeded = true,
      initialStartDate = today,
    )

    val result = validateAddMedicationForm(state)
    val validated = assertNotNull(result.validated)

    assertNull(result.firstError)
    assertEquals("Samplex", validated.medication.name)
    assertEquals("200 mg", validated.medication.strength)
    assertTrue(validated.medication.isAsNeeded)
    assertNull(validated.schedule)
  }

  @Test
  fun trimsAsNeededMedicationFieldsAndClearsBlankStrength() {
    val state = AddMedicationUiState(
      name = "  Samplex  ",
      strength = "   ",
      form = MedicationForm.Tablet,
      unit = " tablet ",
      isAsNeeded = true,
      initialStartDate = today,
    )

    val validated = assertNotNull(validateAddMedicationForm(state).validated)

    assertEquals("Samplex", validated.medication.name)
    assertNull(validated.medication.strength)
    assertEquals("tablet", validated.medication.unit)
    assertTrue(validated.medication.isAsNeeded)
    assertNull(validated.schedule)
  }

  @Test
  fun prepareFormSaveSubmissionFocusesFirstErrorAndStaysIdleWhenInvalid() {
    var nextId = 7
    val submission = prepareFormSaveSubmission(
      state = AddMedicationUiState(initialStartDate = today),
      nextFocusRequestId = { nextId++ },
    )

    assertNull(submission.validated)
    assertFalse(submission.nextState.isSaving)
    assertEquals(FormFocusRequest(FormErrorTarget.Name, requestId = 7), submission.nextState.focusRequest)
    assertEquals(8, nextId)
  }

  @Test
  fun prepareFormSaveSubmissionMarksSavingAndClearsFocusWhenValid() {
    var focusIdCalls = 0
    val validState = AddMedicationUiState(
      name = "Samplex",
      form = MedicationForm.Tablet,
      unit = "tablet",
      isAsNeeded = true,
      initialStartDate = today,
      focusRequest = FormFocusRequest(FormErrorTarget.Name, requestId = 3),
    )

    val submission = prepareFormSaveSubmission(
      state = validState,
      nextFocusRequestId = { ++focusIdCalls },
    )

    assertNotNull(submission.validated)
    assertTrue(submission.nextState.isSaving)
    assertNull(submission.nextState.focusRequest)
    assertEquals(0, focusIdCalls)
  }

  @Test
  fun validatesEndDateBeforeTodayInEditMode() {
    val medication = Medication(
      id = 1L,
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
    )
    val pastStart = LocalDate(2026, 12, 1)
    val schedule = Schedule(
      id = 1L,
      medicationId = 1L,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = pastStart,
      effectiveFrom = Instant.parse("2026-12-01T00:00:00Z"),
    )
    val state = buildEditFormState(medication, schedule, hasIntakes = false, today = today)
      .copy(endDate = LocalDate(2026, 12, 14))

    val result = validateAddMedicationForm(state)

    assertNull(result.validated)
    assertEquals(FormErrorTarget.EndDate, result.firstError)
    assertEquals(EndDateError.BeforeToday, result.updatedState.endDateError)
  }

  @Test
  fun savedAmountsPrefillTheEditFormAndSaveBackUnchanged() {
    val amountsByForm = mapOf(
      MedicationForm.Tablet to listOf("0.25", "0.5", "0.75", "1", "1.5", "2.75", "12"),
      MedicationForm.Capsule to listOf("0.5", "3"),
      MedicationForm.Liquid to listOf("0.05", "0.25", "2.5", "10"),
      MedicationForm.Other to listOf("1", "3"),
    )
    amountsByForm.forEach { (form, amounts) ->
      amounts.forEach { amount ->
        val medication = Medication(id = 1L, name = "Examplin", form = form, unit = "unit")
        val schedule = Schedule(
          id = 1L,
          medicationId = 1L,
          times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse(amount))),
          dayPattern = DayPattern.Daily,
          startDate = today,
          effectiveFrom = Instant.parse("2026-12-15T00:00:00Z"),
        )

        val prefilled = buildEditFormState(medication, schedule, hasIntakes = false, today = today)
        val saved = assertNotNull(validateAddMedicationForm(prefilled).validated?.schedule)

        assertEquals(Amount.parse(amount), saved.times.single().amount, "$form $amount")
        assertFalse(prefilled.hasUnsavedChanges, "$form $amount")
      }
    }
  }

  @Test
  fun prefillShowsWholeAmountsWithoutTrailingZerosForFractionalForms() {
    assertEquals("2" to null, amountToInputFields(Amount.parse("2.00"), AmountInputMode.Fractional))
    assertEquals("" to AmountFraction.Half, amountToInputFields(Amount.parse("0.50"), AmountInputMode.Fractional))
  }

  @Test
  fun savedSnackbarShowsIndefiniteWithRetryAndCloseThenSavedOnSuccessfulRetry() = runTest {
    val savedMessage = "Examplin added. Its next dose is tomorrow at 08:00."
    val failedMessage = "Examplin added, but Tabs couldn't set its reminder. Its doses still appear here."
    val retryLabel = "Try again"
    val shown = mutableListOf<ReminderSnackbarPrompt>()
    var retries = 0
    var retrySucceededCount = 0
    var answeredCount = 0
    var retrySucceededBeforeSecondShow = false

    runReminderSnackbar(
      reminderScheduledInitially = false,
      currentSuccessMessage = { savedMessage },
      failedMessage = failedMessage,
      retryLabel = retryLabel,
      show = { prompt ->
        shown.add(prompt)
        if (shown.size == 1) {
          assertEquals(0, answeredCount)
          SnackbarResult.ActionPerformed
        } else {
          retrySucceededBeforeSecondShow = retrySucceededCount == 1
          SnackbarResult.Dismissed
        }
      },
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = {
          retries += 1
          true
        },
        onRetrySucceeded = { retrySucceededCount += 1 },
        onFinished = { answeredCount += 1 },
      ),
    )

    assertEquals(1, retries)
    assertTrue(retrySucceededBeforeSecondShow)
    assertEquals(1, retrySucceededCount)
    assertEquals(1, answeredCount)
    assertEquals(
      listOf(
        ReminderSnackbarPrompt.RetryableFailure(
          message = failedMessage,
          retryLabel = retryLabel,
        ),
        ReminderSnackbarPrompt.Success(message = savedMessage),
      ),
      shown,
    )
  }

  @Test
  fun savedSnackbarRepeatsFailurePromptWhenRetryFailsUntilDismissed() = runTest {
    val savedMessage = "Examplin added. Its next dose is tomorrow at 08:00."
    val failedMessage = "Examplin added, but Tabs couldn't set its reminder. Its doses still appear here."
    val retryLabel = "Try again"
    val shown = mutableListOf<ReminderSnackbarPrompt>()
    var retries = 0
    var retrySucceededCount = 0
    var answeredCount = 0

    runReminderSnackbar(
      reminderScheduledInitially = false,
      currentSuccessMessage = { savedMessage },
      failedMessage = failedMessage,
      retryLabel = retryLabel,
      show = { prompt ->
        shown.add(prompt)
        if (shown.size == 1) SnackbarResult.ActionPerformed else SnackbarResult.Dismissed
      },
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = {
          retries += 1
          false
        },
        onRetrySucceeded = { retrySucceededCount += 1 },
        onFinished = { answeredCount += 1 },
      ),
    )

    assertEquals(1, retries)
    assertEquals(0, retrySucceededCount)
    assertEquals(1, answeredCount)
    assertEquals(2, shown.size)
    assertTrue(
      shown.all {
        it == ReminderSnackbarPrompt.RetryableFailure(
          message = failedMessage,
          retryLabel = retryLabel,
        )
      },
    )
  }

  @Test
  fun savedSnackbarKeepsNoticeUnconsumedWhenCancelledBeforeAnswer() = runTest {
    val savedMessage = "Examplin added. Its next dose is tomorrow at 08:00."
    val failedMessage = "Examplin added, but Tabs couldn't set its reminder. Its doses still appear here."
    val retryLabel = "Try again"
    var retrySucceededCount = 0
    var answeredCount = 0

    var cancelled = false
    try {
      runReminderSnackbar(
        reminderScheduledInitially = false,
        currentSuccessMessage = { savedMessage },
        failedMessage = failedMessage,
        retryLabel = retryLabel,
        show = { throw CancellationException("recreated") },
        callbacks = ReminderSnackbarCallbacks(
          onRetryReminder = { true },
          onRetrySucceeded = { retrySucceededCount += 1 },
          onFinished = { answeredCount += 1 },
        ),
      )
    } catch (_: CancellationException) {
      cancelled = true
    }

    assertTrue(cancelled)
    assertEquals(0, retrySucceededCount)
    assertEquals(0, answeredCount)
  }
}
