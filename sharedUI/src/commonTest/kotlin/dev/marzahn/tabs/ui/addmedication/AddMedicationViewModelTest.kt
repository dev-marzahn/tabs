package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AddMedicationViewModelTest {

  private val testDispatcher = StandardTestDispatcher()
  private val londonZone = TimeZone.of("Europe/London")
  private val fixedNow = Instant.parse("2026-12-15T10:00:00Z")
  private val today = LocalDate(2026, 12, 15)

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun initialStateHasEmptyFieldsNoSuggestedAmountAndTodayStartDate() {
    val harness = createHarness()
    val state = harness.viewModel.uiState.value

    assertEquals("", state.name)
    assertEquals("", state.strength)
    assertNull(state.form)
    assertEquals("", state.unit)
    assertEquals(1, state.times.size)
    assertNull(state.times.single().time)
    assertEquals("", state.times.single().amountText)
    assertNull(state.times.single().fraction)
    assertEquals(DayPatternMode.EveryDay, state.dayPatternMode)
    assertEquals(today, state.startDate)
    assertNull(state.endDate)
    assertFalse(state.hasUnsavedChanges)
  }

  @Test
  fun selectingFormFillsDefaultUnitAndSwitchingAwayFromTabletClearsFraction() {
    val harness = createHarness()
    val vm = harness.viewModel

    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
    assertEquals("tablet", vm.uiState.value.unit)
    assertEquals(AmountInputMode.Fractional, vm.uiState.value.amountInputMode)

    vm.onEvent(AddMedicationEvent.FractionToggled(0, AmountFraction.Half))
    assertEquals(AmountFraction.Half, vm.uiState.value.times.single().fraction)

    vm.onEvent(AddMedicationEvent.FractionToggled(0, AmountFraction.Half))
    assertNull(vm.uiState.value.times.single().fraction)

    vm.onEvent(AddMedicationEvent.FractionToggled(0, AmountFraction.Quarter))
    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Liquid))
    assertEquals("ml", vm.uiState.value.unit)
    assertEquals(AmountInputMode.Decimal, vm.uiState.value.amountInputMode)
    assertNull(vm.uiState.value.times.single().fraction)

    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Other))
    assertEquals("", vm.uiState.value.unit)
    assertEquals(AmountInputMode.Whole, vm.uiState.value.amountInputMode)
  }

  @Test
  fun onlyTheOriginalChoiceReopensTheEditedDraft() {
    val vm = createHarness().viewModel
    val entry = CatalogueEntry("Examplin", "10 mg", MedicationForm.Tablet, emptyList())
    assertFalse(vm.showDetails.value)
    vm.choose(MedicationChoice(entry))
    assertTrue(vm.showDetails.value)
    vm.onEvent(AddMedicationEvent.NameChanged("Renamed"))
    vm.onEvent(AddMedicationEvent.StrengthChanged("Changed"))
    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Other))
    vm.onEvent(AddMedicationEvent.UnitChanged("piece"))
    vm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    vm.onEvent(AddMedicationEvent.AmountChanged(0, "2"))
    vm.onEvent(AddMedicationEvent.ScheduleKindSelected(true))
    val draft = vm.uiState.value
    vm.onEvent(AddMedicationEvent.RequestClose)
    assertFalse(vm.showDetails.value)
    assertFalse(vm.uiState.value.showDiscardDialog)
    vm.choose(MedicationChoice(entry.copy()))
    assertEquals(draft, vm.uiState.value)
    vm.onEvent(AddMedicationEvent.RequestClose)
    vm.choose(MedicationChoice(" Examplin "))
    assertEquals(AddMedicationUiState(initialStartDate = draft.today, name = "Examplin"), vm.uiState.value)
    vm.onEvent(AddMedicationEvent.NameChanged("New"))
    vm.onEvent(AddMedicationEvent.RequestClose)
    vm.choose(MedicationChoice("Examplin"))
    assertEquals("New", vm.uiState.value.name)
    vm.onEvent(AddMedicationEvent.RequestClose)
    vm.onEvent(AddMedicationEvent.RequestClose)
    assertTrue(vm.uiState.value.showDiscardDialog)
  }

  @Test
  fun addingAndRemovingTimeCardsNeverRemovesLastCard() {
    val harness = createHarness()
    val vm = harness.viewModel

    vm.onEvent(AddMedicationEvent.RemoveTime(0))
    assertEquals(1, vm.uiState.value.times.size)

    vm.onEvent(AddMedicationEvent.AddTime)
    assertEquals(2, vm.uiState.value.times.size)
    val secondId = vm.uiState.value.times[1].id

    vm.onEvent(AddMedicationEvent.RemoveTime(0))
    assertEquals(listOf(secondId), vm.uiState.value.times.map { it.id })
  }

  @Test
  fun savesMedicationAndMultiTimeScheduleWithFractionsAndReschedulesReminders() = runTest(testDispatcher) {
    val harness = createHarness()
    val vm = harness.viewModel
    val effects = mutableListOf<AddMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }

    vm.choose(MedicationChoice(CatalogueEntry("Examplin", "10 mg", MedicationForm.Tablet, emptyList())))
    vm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    vm.onEvent(AddMedicationEvent.AmountChanged(0, "1"))
    vm.onEvent(AddMedicationEvent.AddTime)
    val secondId = vm.uiState.value.times[1].id
    vm.onEvent(AddMedicationEvent.TimeSelected(secondId, LocalTime(21, 0)))
    vm.onEvent(AddMedicationEvent.FractionToggled(secondId, AmountFraction.Half))
    vm.onEvent(AddMedicationEvent.DayPatternSelected(DayPatternMode.SomeDays))
    vm.onEvent(AddMedicationEvent.WeekdayToggled(DayOfWeek.TUESDAY))
    vm.onEvent(AddMedicationEvent.WeekdayToggled(DayOfWeek.THURSDAY))
    vm.onEvent(AddMedicationEvent.EndDateSelected(LocalDate(2027, 1, 15)))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), effects)
    assertEquals(1, harness.reminderScheduler.rescheduleCalls)

    val savedMeds = harness.medicationRepository.getAll()
    assertEquals(1, savedMeds.size)
    assertEquals("Examplin", savedMeds.single().name)
    assertEquals("10 mg", savedMeds.single().strength)
    assertEquals(MedicationForm.Tablet, savedMeds.single().form)
    assertEquals("tablet", savedMeds.single().unit)

    val savedSchedules = harness.scheduleRepository.getForMedication(savedMeds.single().id)
    assertEquals(1, savedSchedules.size)
    val schedule = savedSchedules.single()
    assertEquals(2, schedule.times.size)
    assertEquals(LocalTime(8, 0), schedule.times[0].time)
    assertEquals(Amount.parse("1"), schedule.times[0].amount)
    assertEquals(LocalTime(21, 0), schedule.times[1].time)
    assertEquals(Amount.parse("0.5"), schedule.times[1].amount)
    assertEquals(
      DayPattern.Weekdays(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
      schedule.dayPattern,
    )
    assertEquals(today, schedule.startDate)
    assertEquals(LocalDate(2027, 1, 15), schedule.endDate)

    val notice = assertNotNull(harness.savedNoticeHolder.notice.value)
    assertEquals("Examplin", notice.medicationName)
    assertEquals(LocalDateTime(2026, 12, 15, 21, 0), notice.nextDoseAt)
    assertTrue(notice.reminderScheduled)
    collector.cancel()
  }

  @Test
  fun savesLiquidDecimalAndWholePlusFractionAmountsExactly() = runTest(testDispatcher) {
    val liquidHarness = createHarness()
    val liquidVm = liquidHarness.viewModel
    val liquidEffects = mutableListOf<AddMedicationEffect>()
    val liquidCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      liquidVm.effects.collect { liquidEffects += it }
    }

    liquidVm.onEvent(AddMedicationEvent.NameChanged("Sampline"))
    liquidVm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Liquid))
    liquidVm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    liquidVm.onEvent(AddMedicationEvent.AmountChanged(0, "2.5"))
    liquidVm.onEvent(AddMedicationEvent.DayPatternSelected(DayPatternMode.EveryFewDays))
    liquidVm.onEvent(AddMedicationEvent.IntervalDaysChanged("3"))
    liquidVm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), liquidEffects)
    val liquidSchedule = liquidHarness.scheduleRepository.getAll().single()
    assertEquals(Amount.parse("2.5"), liquidSchedule.times.single().amount)
    assertEquals(DayPattern.EveryNDays(3), liquidSchedule.dayPattern)
    assertNull(liquidSchedule.endDate)
    assertEquals(
      LocalDateTime(2026, 12, 18, 8, 0),
      liquidHarness.savedNoticeHolder.notice.value?.nextDoseAt,
    )
    liquidCollector.cancel()

    val fractionHarness = createHarness()
    val fractionVm = fractionHarness.viewModel
    val fractionEffects = mutableListOf<AddMedicationEffect>()
    val fractionCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      fractionVm.effects.collect { fractionEffects += it }
    }

    fractionVm.onEvent(AddMedicationEvent.NameChanged("Examplin"))
    fractionVm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
    fractionVm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    fractionVm.onEvent(AddMedicationEvent.AmountChanged(0, "1"))
    fractionVm.onEvent(AddMedicationEvent.FractionToggled(0, AmountFraction.ThreeQuarters))
    fractionVm.onEvent(AddMedicationEvent.AddTime)
    val secondId = fractionVm.uiState.value.times[1].id
    fractionVm.onEvent(AddMedicationEvent.TimeSelected(secondId, LocalTime(20, 0)))
    fractionVm.onEvent(AddMedicationEvent.AmountChanged(secondId, "2"))
    fractionVm.onEvent(AddMedicationEvent.FractionToggled(secondId, AmountFraction.Quarter))
    fractionVm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), fractionEffects)
    val fractionSchedule = fractionHarness.scheduleRepository.getAll().single()
    assertEquals(Amount.parse("1.75"), fractionSchedule.times[0].amount)
    assertEquals(Amount.parse("2.25"), fractionSchedule.times[1].amount)
    fractionCollector.cancel()
  }

  @Test
  fun invalidAmountInputIsKeptUntouchedAndRejectedOnSaveWithoutRewriting() = runTest(testDispatcher) {
    val harness = createHarness()
    val vm = harness.viewModel

    vm.onEvent(AddMedicationEvent.NameChanged("Examplin"))
    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
    vm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    vm.onEvent(AddMedicationEvent.AmountChanged(0, "1.5"))

    assertEquals("1.5", vm.uiState.value.times.single().amountText)

    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertTrue(vm.uiState.value.times.single().amountError)
    assertEquals("1.5", vm.uiState.value.times.single().amountText)
    assertEquals(FormErrorTarget.Amount(0), vm.uiState.value.focusRequest?.target)
    assertTrue(harness.medicationRepository.getAll().isEmpty())

    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Liquid))
    vm.onEvent(AddMedicationEvent.AmountChanged(0, "2,5"))
    assertEquals("2,5", vm.uiState.value.times.single().amountText)

    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertTrue(vm.uiState.value.times.single().amountError)
    assertTrue(harness.medicationRepository.getAll().isEmpty())
  }

  @Test
  fun savingInvalidFormSetsErrorsAndMovesFocusTargetToFirstError() {
    val harness = createHarness()
    val vm = harness.viewModel

    vm.onEvent(AddMedicationEvent.Save)
    assertTrue(vm.uiState.value.nameError)
    assertEquals(FormErrorTarget.Name, vm.uiState.value.focusRequest?.target)
    assertEquals(0, harness.reminderScheduler.rescheduleCalls)

    vm.onEvent(AddMedicationEvent.FocusHandled)
    assertNull(vm.uiState.value.focusRequest)

    vm.onEvent(AddMedicationEvent.NameChanged("Examplin"))
    vm.onEvent(AddMedicationEvent.Save)
    assertFalse(vm.uiState.value.nameError)
    assertTrue(vm.uiState.value.formError)
    assertEquals(FormErrorTarget.Form, vm.uiState.value.focusRequest?.target)
  }

  @Test
  fun leavingCleanClosesImmediatelyAndLeavingDirtyOpensDiscardDialog() = runTest(testDispatcher) {
    val harness = createHarness()
    val vm = harness.viewModel
    val cleanEffects = mutableListOf<AddMedicationEffect>()
    val cleanCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { cleanEffects += it }
    }

    vm.onEvent(AddMedicationEvent.RequestClose)
    runCurrent()
    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Dismissed), cleanEffects)
    assertFalse(vm.uiState.value.showDiscardDialog)
    cleanCollector.cancel()

    val dirtyHarness = createHarness()
    val dirtyVm = dirtyHarness.viewModel
    val dirtyEffects = mutableListOf<AddMedicationEffect>()
    val dirtyCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      dirtyVm.effects.collect { dirtyEffects += it }
    }

    dirtyVm.onEvent(AddMedicationEvent.NameChanged("Examplin"))
    assertTrue(dirtyVm.uiState.value.hasUnsavedChanges)

    dirtyVm.onEvent(AddMedicationEvent.RequestClose)
    runCurrent()
    assertTrue(dirtyVm.uiState.value.showDiscardDialog)
    assertTrue(dirtyEffects.isEmpty())

    dirtyVm.onEvent(AddMedicationEvent.DismissDiscard)
    runCurrent()
    assertFalse(dirtyVm.uiState.value.showDiscardDialog)
    assertTrue(dirtyEffects.isEmpty())

    dirtyVm.onEvent(AddMedicationEvent.RequestClose)
    dirtyVm.onEvent(AddMedicationEvent.ConfirmDiscard)
    runCurrent()
    assertFalse(dirtyVm.uiState.value.showDiscardDialog)
    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Dismissed), dirtyEffects)
    dirtyCollector.cancel()
  }

  @Test
  fun closeAndDiscardAreIgnoredWhileSaveIsInFlight() = runTest(testDispatcher) {
    val gate = CompletableDeferred<Unit>()
    val harness = createHarness()
    harness.scheduleDao.onBeforeTransaction = { gate.await() }
    val vm = harness.viewModel
    val effects = mutableListOf<AddMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }

    assertFalse(vm.uiState.value.interceptsSystemBack)
    fillValidTablet(vm)
    assertTrue(vm.uiState.value.interceptsSystemBack)
    vm.onEvent(AddMedicationEvent.Save)
    runCurrent()
    assertTrue(vm.uiState.value.isSaving)
    assertTrue(vm.uiState.value.interceptsSystemBack)

    vm.onEvent(AddMedicationEvent.RequestClose)
    vm.onEvent(AddMedicationEvent.ConfirmDiscard)
    runCurrent()
    assertFalse(vm.uiState.value.showDiscardDialog)
    assertTrue(effects.isEmpty())

    gate.complete(Unit)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), effects)
    assertEquals(1, harness.medicationRepository.getAll().size)
    collector.cancel()
  }

  @Test
  fun scheduleInsertFailureLeavesZeroMedicationsAndRetrySavesExactlyOne() = runTest(testDispatcher) {
    val harness = createHarness()
    harness.scheduleDao.scheduleInsertFailure = IllegalStateException("Disk full")
    val vm = harness.viewModel
    val effects = mutableListOf<AddMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }

    fillValidTablet(vm)
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertFalse(vm.uiState.value.isSaving)
    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.SaveFailed), effects)
    assertTrue(harness.medicationRepository.getAll().isEmpty())
    assertTrue(harness.scheduleRepository.getAll().isEmpty())

    harness.scheduleDao.scheduleInsertFailure = null
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf(AddMedicationEffect.SaveFailed, AddMedicationEffect.Saved), effects)
    assertEquals(1, harness.medicationRepository.getAll().size)
    assertEquals(1, harness.scheduleRepository.getAll().size)
    collector.cancel()
  }

  @Test
  fun rescheduleFailureAfterCommitStillReportsSavedAndSecondSaveTapDoesNotDuplicate() = runTest(testDispatcher) {
    val harness = createHarness()
    harness.reminderScheduler.rescheduleFailure = IllegalStateException("Alarm failure")
    val vm = harness.viewModel
    val effects = mutableListOf<AddMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }

    fillValidTablet(vm)
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), effects)
    assertEquals(1, harness.medicationRepository.getAll().size)
    assertEquals(1, harness.scheduleRepository.getAll().size)
    val notice = assertNotNull(harness.savedNoticeHolder.notice.value)
    assertEquals("Examplin", notice.medicationName)
    assertFalse(notice.reminderScheduled)
    collector.cancel()
  }

  @Test
  fun addingAsNeededMedicationSavesWithoutScheduleOrReminderAndPostsAsNeededNotice() = runTest(testDispatcher) {
    val harness = createHarness()
    val vm = harness.viewModel
    val effects = mutableListOf<AddMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }

    vm.onEvent(AddMedicationEvent.NameChanged("Samplex"))
    vm.onEvent(AddMedicationEvent.StrengthChanged("200 mg"))
    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
    vm.onEvent(AddMedicationEvent.ScheduleKindSelected(isAsNeeded = true))
    assertTrue(vm.uiState.value.hasUnsavedChanges)

    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<AddMedicationEffect>(AddMedicationEffect.Saved), effects)
    val saved = harness.medicationRepository.getAll().single()
    assertEquals("Samplex", saved.name)
    assertEquals("200 mg", saved.strength)
    assertTrue(saved.isAsNeeded)
    assertTrue(harness.scheduleRepository.getAll().isEmpty())
    assertEquals(0, harness.reminderScheduler.rescheduleCalls)
    val notice = assertNotNull(harness.savedNoticeHolder.notice.value)
    assertEquals("Samplex", notice.medicationName)
    assertNull(notice.nextDoseAt)
    assertTrue(notice.isAsNeeded)
    assertTrue(notice.reminderScheduled)
    collector.cancel()
  }

  @Test
  fun switchingToAsNeededCountsAsUnsavedChange() {
    val vm = createHarness().viewModel
    assertFalse(vm.uiState.value.hasUnsavedChanges)

    vm.onEvent(AddMedicationEvent.ScheduleKindSelected(isAsNeeded = true))

    assertTrue(vm.uiState.value.hasUnsavedChanges)
  }

  private fun fillValidTablet(vm: AddMedicationViewModel) {
    vm.onEvent(AddMedicationEvent.NameChanged("Examplin"))
    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
    vm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
    vm.onEvent(AddMedicationEvent.AmountChanged(0, "1"))
  }

  private fun createHarness(): TestHarness {
    val scheduleDao = InMemoryScheduleDao()
    val medicationDao = InMemoryMedicationDao(scheduleDao)
    val intakeDao = InMemoryIntakeDao()
    val tx = InMemoryTransactionRunner(medicationDao, scheduleDao)
    val reminderScheduler = FakeReminderScheduler()
    val clock = FakeClock(fixedNow)
    val timeZoneProvider = TimeZoneProvider { londonZone }
    val versioning = ScheduleVersioning(scheduleDao)
    val scheduleRepository = ScheduleRepository(
      scheduleDao,
      versioning,
      medicationDao,
      tx,
      reminderScheduler,
      clock,
      timeZoneProvider,
    )
    val medicationRepository = MedicationRepository(
      medicationDao,
      NoStockDao,
      versioning,
      intakeDao,
      tx,
      reminderScheduler,
      clock,
    )
    val intakeRepository = IntakeRepository(tx, intakeDao, scheduleDao, reminderScheduler, clock, timeZoneProvider)
    val doses = Doses(
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      intakeRepository = intakeRepository,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
    )
    val savedNoticeHolder = SavedMedicationNoticeHolder()
    val viewModel = AddMedicationViewModel(
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      doses = doses,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      savedNoticeHolder = savedNoticeHolder,
    )
    return TestHarness(
      viewModel = viewModel,
      scheduleDao = scheduleDao,
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      reminderScheduler = reminderScheduler,
      savedNoticeHolder = savedNoticeHolder,
    )
  }

  private data class TestHarness(
    val viewModel: AddMedicationViewModel,
    val scheduleDao: InMemoryScheduleDao,
    val medicationRepository: MedicationRepository,
    val scheduleRepository: ScheduleRepository,
    val reminderScheduler: FakeReminderScheduler,
    val savedNoticeHolder: SavedMedicationNoticeHolder,
  )
}
