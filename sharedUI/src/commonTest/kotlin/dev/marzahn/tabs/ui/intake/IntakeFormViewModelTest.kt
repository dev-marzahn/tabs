package dev.marzahn.tabs.ui.intake

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IntakeFormViewModelTest {

  private val utc = TimeZone.UTC
  private val today = LocalDate(2026, 12, 15)
  private val now = LocalDateTime(today, LocalTime(13, 5)).toInstant(utc)
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loggingAnAsNeededMedicationRecordsTheIntakeAndPostsLogged() = withHarness {
    val samplex = addMedication("Samplex", MedicationForm.Tablet, "tablet", isAsNeeded = true)
    val viewModel = createViewModel(IntakeTarget.Log(samplex.id))
    val form = awaitForm(viewModel)
    assertEquals(samplex, form.draft.medication)
    assertFalse(form.showChoicesHelp)
    assertTrue(form.time.isNow)

    viewModel.onAmountChange("1")
    viewModel.onFractionToggle(AmountFraction.Half)
    viewModel.onTimeSelected(LocalTime(11, 15))
    viewModel.onSave()
    testScope.runCurrent()

    val recorded = unscheduled.forDate(today, utc).single()
    assertEquals(samplex.id, recorded.medicationId)
    assertEquals(Amount.parse("1.5"), recorded.amount)
    assertEquals(LocalDateTime(today, LocalTime(11, 15)).toInstant(utc), recorded.takenAt)
    assertEquals(IntakeOutcome.Logged("Samplex", LocalTime(11, 15)), noticeHolder.notice.value?.outcome)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
  }

  @Test
  fun anotherMedicationListsEveryActiveMedicationAndRequiresAChoiceAndAnAmount() = withHarness {
    addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val archived = addMedication("Placebrin", MedicationForm.Tablet, "tablet")
    medications.archive(archived.id)
    addMedication("Demoxil", MedicationForm.Capsule, "capsule")

    val viewModel = createViewModel(IntakeTarget.Log(medicationId = null))
    val form = awaitForm(viewModel)
    assertEquals(listOf("Demoxil", "Examplin"), form.choices.map { it.name })
    assertTrue(form.showChoicesHelp)
    assertNull(form.draft.medication)

    viewModel.onAmountChange("0")
    viewModel.onSave()
    testScope.runCurrent()

    val invalid = awaitForm(viewModel)
    assertTrue(invalid.errors.medicationMissing)
    assertTrue(invalid.errors.amount)
    assertTrue(unscheduled.forDate(today, utc).isEmpty())
    assertEquals(listOf<IntakeEffect>(IntakeEffect.FocusError(IntakeField.Medication)), effects)

    val scheduled = form.choices.last()
    viewModel.onMedicationSelected(scheduled)
    viewModel.onAmountChange("")
    viewModel.onFractionToggle(AmountFraction.Half)
    viewModel.onSave()
    testScope.runCurrent()
    val extra = unscheduled.forDate(today, utc).single()
    assertEquals(scheduled.id, extra.medicationId)
    assertEquals(Amount.parse("0.5"), extra.amount)
    assertNull(extra.dose)
  }

  @Test
  fun archivingPreservesBothFractionOnlyAndMixedAmountsThroughReselection() = withHarness {
    val replacement = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val viewModel = createViewModel(IntakeTarget.Log(null))
    for (whole in listOf("", "1")) {
      val selected = addMedication("Examplin", MedicationForm.Tablet, "tablet")
      awaitForm(viewModel)
      viewModel.onMedicationSelected(selected)
      viewModel.onAmountChange(whole)
      viewModel.onFractionToggle(AmountFraction.Half)
      medications.archive(selected.id)
      val gone = awaitForm(viewModel)
      assertNull(gone.draft.medication)
      assertEquals(AmountFraction.Half, gone.draft.fraction)
      viewModel.onMedicationSelected(replacement)
      assertEquals(whole, awaitForm(viewModel).draft.amountText)
      assertEquals(AmountFraction.Half, awaitForm(viewModel).draft.fraction)
      viewModel.onFractionToggle(AmountFraction.Half)
    }
  }

  @Test
  fun aTimeLaterThanNowBlocksSaving() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val viewModel = createViewModel(IntakeTarget.Log(examplin.id))
    awaitForm(viewModel)

    viewModel.onTimeSelected(LocalTime(13, 6))
    viewModel.onSave()
    viewModel.onAmountChange("1")
    viewModel.onSave()
    testScope.runCurrent()

    assertTrue(awaitForm(viewModel).time.isLaterThanNow)
    assertTrue(unscheduled.forDate(today, utc).isEmpty())
    assertEquals(
      listOf<IntakeEffect>(IntakeEffect.FocusError(IntakeField.Amount), IntakeEffect.FocusError(IntakeField.TakenAt)),
      effects,
    )
  }

  @Test
  fun archivingTheChosenMedicationClearsTheChoiceAndKeepsTheAmount() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    addMedication("Demoxil", MedicationForm.Capsule, "capsule")
    val viewModel = createViewModel(IntakeTarget.Log(examplin.id))
    awaitForm(viewModel)
    viewModel.onAmountChange("2")

    medications.archive(examplin.id)
    testScope.runCurrent()

    val form = awaitForm(viewModel)
    assertTrue(form.errors.medicationGone)
    assertNull(form.draft.medication)
    assertEquals("2", form.draft.amountText)
    assertEquals(listOf("Demoxil"), form.choices.map { it.name })
  }

  @Test
  fun aMedicationArchivedBetweenTheTapOnSaveAndTheWriteIsAskedForAgain() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val viewModel = createViewModel(IntakeTarget.Log(examplin.id))
    awaitForm(viewModel)
    viewModel.onAmountChange("2")

    viewModel.onSave()
    medications.archive(examplin.id)

    val form = awaitForm(viewModel)
    assertTrue(form.errors.medicationGone)
    assertFalse(form.isSaving)
    assertEquals("2", form.draft.amountText)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.FocusError(IntakeField.Medication)), effects)
    assertTrue(unscheduled.forDate(today, utc).isEmpty())
  }

  @Test
  fun editingChangesTheAmountAndTimeAndPostsSaved() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(
      examplin.id,
      UnscheduledIntakeEntry(Amount.parse("0.5"), at(LocalTime(9, 0)), clock.now, utc),
    )

    val viewModel = createViewModel(IntakeTarget.Edit(intake.id))
    val form = awaitForm(viewModel)
    assertTrue(form.isEdit)
    assertEquals("", form.draft.amountText)
    assertEquals(AmountFraction.Half, form.draft.fraction)
    assertEquals(LocalTime(9, 0), form.time.time)
    assertEquals(SavedIntakeSummary(examplin, Amount.parse("0.5"), LocalTime(9, 0)), form.saved)

    viewModel.onAmountChange("1")
    viewModel.onTimeSelected(LocalTime(9, 30))
    viewModel.onSave()
    testScope.runCurrent()

    val updated = unscheduled.forDate(today, utc).single()
    assertEquals(Amount.parse("1.5"), updated.amount)
    assertEquals(at(LocalTime(9, 30)), updated.takenAt)
    assertEquals(IntakeOutcome.Saved, noticeHolder.notice.value?.outcome)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
  }

  @Test
  fun removingAnIntakeAsksFirstThenDeletesItAndPostsRemoved() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(
      examplin.id,
      UnscheduledIntakeEntry(Amount.parse("1"), at(LocalTime(9, 0)), clock.now, utc),
    )
    val viewModel = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(viewModel)

    viewModel.onRequestRemove()
    assertEquals(IntakeDialog.Remove, awaitForm(viewModel).dialog)
    viewModel.onConfirmRemove()
    testScope.runCurrent()

    assertTrue(unscheduled.forDate(today, utc).isEmpty())
    assertEquals(IntakeOutcome.Removed, noticeHolder.notice.value?.outcome)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
  }

  @Test
  fun editingAnIntakeThatIsGoneClosesWithGone() = withHarness {
    val viewModel = createViewModel(IntakeTarget.Edit(intakeId = 42))
    testScope.runCurrent()

    assertEquals(IntakeOutcome.Gone, noticeHolder.notice.value?.outcome)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
    assertIs<IntakeUiState.Loading>(viewModel.uiState.value)
  }

  @Test
  fun unreadableMedicationsShowTheError() = withHarness {
    medicationDao.failObserve = true
    val viewModel = createViewModel(IntakeTarget.Log(medicationId = null))
    testScope.runCurrent()

    assertEquals(IntakeUiState.Error(isEdit = false), viewModel.uiState.value)
  }

  @Test
  fun closingWithChangesAsksToDiscardAndClosingUntouchedDoesNot() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val viewModel = createViewModel(IntakeTarget.Log(examplin.id))
    awaitForm(viewModel)

    viewModel.onAmountChange("1")
    viewModel.onRequestClose()
    assertEquals(IntakeDialog.Discard, awaitForm(viewModel).dialog)
    assertTrue(effects.isEmpty())

    viewModel.onConfirmDiscard()
    testScope.runCurrent()
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
    assertNull(noticeHolder.notice.value)
    assertTrue(unscheduled.forDate(today, utc).isEmpty())
  }

  @Test
  fun systemBackIsInterceptedOnlyWithChangesOrWhileSaving() = withHarness {
    val examplin = addMedication("Examplin", MedicationForm.Tablet, "tablet")
    val viewModel = createViewModel(IntakeTarget.Log(examplin.id))
    assertFalse(awaitForm(viewModel).interceptsSystemBack)

    viewModel.onAmountChange("1")
    assertTrue(awaitForm(viewModel).interceptsSystemBack)

    viewModel.onSave()
    val saving = assertIs<IntakeUiState.Form>(viewModel.uiState.value)
    assertTrue(saving.isSaving)
    assertTrue(saving.interceptsSystemBack)
  }

  @Test
  fun unitChangeBeforeSaveRequiresReentryEvenWhenTheDropdownHasNotRefreshed() = withHarness {
    val initial = addMedication("Samplex", MedicationForm.Tablet, "tablet", isAsNeeded = true)
    val vm = createViewModel(IntakeTarget.Log(initial.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    val liquid = medications.updateDetails(
      initial.id,
      MedicationDetailsUpdate("Samplex liquid", form = MedicationForm.Liquid, unit = "ml"),
    )
    vm.onSave()
    val refreshed = awaitForm(vm)
    assertTrue(unscheduled.forDate(today).isEmpty())
    assertEquals(liquid, refreshed.draft.medication)
    assertEquals("", refreshed.draft.amountText)
    assertFalse(refreshed.isSaving)
    vm.onAmountChange("2.5")
    vm.onSave()
    testScope.runCurrent()
    assertEquals(Amount.parse("2.5"), unscheduled.forDate(today).single().amount)
  }

  @Test
  fun nowTicksAndSavingUsesTheMinuteAtTheTapNotTheWrite() = withHarness {
    val medication = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val vm = createViewModel(IntakeTarget.Log(medication.id))
    awaitForm(vm)
    vm.onAmountChange("1")
    clock.now = at(LocalTime(13, 6))
    testScope.advanceTimeBy(60_000)
    assertEquals(LocalTime(13, 6), awaitForm(vm).time.time)
    vm.onSave()
    clock.now = at(LocalTime(13, 7))
    testScope.runCurrent()
    assertEquals(at(LocalTime(13, 6)), unscheduled.forDate(today).single().takenAt)
  }

  @Test
  fun savingAndEditingKeepTheDayOfTheTapWhenTheTimeZoneChangesBeforeTheWrite() = withHarness {
    val dayAlreadyTomorrow = TimeZone.of("Pacific/Kiritimati")
    val medication = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val logging = createViewModel(IntakeTarget.Log(medication.id))
    awaitForm(logging)
    logging.onAmountChange("1")
    logging.onTimeSelected(LocalTime(9, 0))
    logging.onSave()
    timeZoneProvider.zone = dayAlreadyTomorrow
    testScope.runCurrent()
    val logged = unscheduled.forDate(today, utc).single()
    assertEquals(at(LocalTime(9, 0)), logged.takenAt)

    timeZoneProvider.zone = utc
    viewModelStore.clear()
    val editing = createViewModel(IntakeTarget.Edit(logged.id))
    awaitForm(editing)
    editing.onTimeSelected(LocalTime(9, 30))
    editing.onSave()
    timeZoneProvider.zone = dayAlreadyTomorrow
    testScope.runCurrent()
    assertEquals(at(LocalTime(9, 30)), unscheduled.forDate(today, utc).single().takenAt)
  }

  @Test
  fun editingAmountPreservesTheSecondOccurrenceOfAnAutumnMinute() = withHarness(TimeZone.of("Europe/London")) {
    clock.now = kotlin.time.Instant.parse("2026-10-25T03:00:00Z")
    val original = kotlin.time.Instant.parse("2026-10-25T01:15:32Z")
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(
      med.id,
      UnscheduledIntakeEntry(Amount.parse("1"), original, clock.now, timeZoneProvider.zone),
    )
    val vm = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    vm.onSave()
    testScope.runCurrent()
    val saved = unscheduled.forDate(LocalDate(2026, 10, 25)).single()
    assertEquals(Amount.parse("2"), saved.amount)
    assertEquals(original, saved.takenAt)
  }

  @Test
  fun springGapKeepsTheDraftUntilARealMinuteIsSelected() = withHarness(TimeZone.of("Europe/London")) {
    clock.now = kotlin.time.Instant.parse("2026-03-29T03:00:00Z")
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val vm = createViewModel(IntakeTarget.Log(med.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    vm.onTimeSelected(LocalTime(1, 15))
    vm.onSave()
    testScope.runCurrent()
    val day = LocalDate(2026, 3, 29)
    assertTrue(unscheduled.forDate(day).isEmpty())
    assertEquals(LocalTime(1, 15), awaitForm(vm).time.time)
    vm.onTimeSelected(LocalTime(2, 15))
    vm.onSave()
    testScope.runCurrent()
    assertEquals(Amount.parse("2"), unscheduled.forDate(day).single().amount)
  }

  @Test
  fun midnightClosesDirtyEditWithoutReportingDeletion() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(med.id, UnscheduledIntakeEntry(Amount.parse("1"), clock.now, clock.now, utc))
    val vm = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    clock.now = kotlin.time.Instant.parse("2026-12-16T00:00:00Z")
    vm.onSave()
    testScope.runCurrent()
    assertEquals(intake, unscheduled.forDate(today).single())
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
    assertEquals(IntakeOutcome.Expired, noticeHolder.notice.value?.outcome)
  }

  @Test
  fun timeOnlyEditKeepsHalfATabletAfterTheFormChangedToOther() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Other, "tablet")
    val intake = unscheduled.record(med.id, UnscheduledIntakeEntry(Amount.parse("0.5"), clock.now, clock.now, utc))
    val vm = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(vm)
    vm.onTimeSelected(LocalTime(11, 15))
    vm.onSave()
    testScope.runCurrent()
    val saved = unscheduled.forDate(today).single()
    assertEquals(at(LocalTime(11, 15)), saved.takenAt)
    assertEquals(intake.amount, saved.amount)
  }

  @Test
  fun failedRefreshReplacesStaleChoicesWithError() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val vm = createViewModel(IntakeTarget.Log(med.id))
    awaitForm(vm)
    medicationDao.failObserve = true
    medications.archive(med.id)
    testScope.runCurrent()
    assertEquals(IntakeUiState.Error(isEdit = false), vm.uiState.value)
  }

  @Test
  fun failedEditReadIsNotDeletion() = withHarness {
    intakeDao.readFailure = IllegalStateException()
    val vm = createViewModel(IntakeTarget.Edit(42))
    testScope.runCurrent()
    assertEquals(IntakeUiState.Error(isEdit = true), vm.uiState.value)
    assertTrue(effects.isEmpty())
  }

  @Test
  fun unreadableMedicationAfterFailedSaveKeepsTheSelectionForRetry() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val vm = createViewModel(IntakeTarget.Log(med.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    medicationDao.lookupFailure = IllegalStateException()
    vm.onSave()

    val form = awaitForm(vm)
    assertEquals(med, form.draft.medication)
    assertFalse(form.errors.medicationGone)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.SaveFailed), effects)

    medicationDao.lookupFailure = null
    vm.onSave()
    testScope.runCurrent()
    assertEquals(Amount.parse("2"), unscheduled.forDate(today).single().amount)
  }

  @Test
  fun unreadableIntakeAfterFailedSaveKeepsTheDraftUntilDeletionIsConfirmed() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(med.id, UnscheduledIntakeEntry(Amount.parse("1"), clock.now, clock.now, utc))
    val vm = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(vm)
    vm.onAmountChange("2")
    unscheduled.delete(intake.id)
    intakeDao.readFailure = IllegalStateException()
    vm.onSave()

    val form = awaitForm(vm)
    assertEquals("2", form.draft.amountText)
    assertFalse(form.isSaving)
    assertEquals(listOf<IntakeEffect>(IntakeEffect.SaveFailed), effects)
    assertNull(noticeHolder.notice.value)

    intakeDao.readFailure = null
    vm.onSave()
    testScope.runCurrent()
    assertEquals(IntakeOutcome.Gone, noticeHolder.notice.value?.outcome)
  }

  @Test
  fun deletionBetweenLoadAndSaveDoesNotRecreateAnIntake() = withHarness {
    val med = addMedication("Samplex", MedicationForm.Tablet, "tablet")
    val intake = unscheduled.record(med.id, UnscheduledIntakeEntry(Amount.parse("1"), clock.now, clock.now, utc))
    val vm = createViewModel(IntakeTarget.Edit(intake.id))
    awaitForm(vm)
    unscheduled.delete(intake.id)
    vm.onAmountChange("2")
    vm.onSave()
    testScope.runCurrent()
    assertEquals(IntakeOutcome.Gone, noticeHolder.notice.value?.outcome)
    assertTrue(unscheduled.forDate(today).isEmpty())
  }

  @Test
  fun untouchedCloseNeedsNoConfirmation() = withHarness {
    val vm = createViewModel(IntakeTarget.Log(null))
    awaitForm(vm)
    vm.onRequestClose()
    testScope.runCurrent()
    assertEquals(listOf<IntakeEffect>(IntakeEffect.Close), effects)
  }

  private fun at(time: LocalTime) = LocalDateTime(today, time).toInstant(utc)

  private fun withHarness(zone: TimeZone = utc, block: suspend TestHarness.() -> Unit) = runTest(testDispatcher) {
    val scheduleDao = InMemoryScheduleDao()
    val medicationDao = InMemoryMedicationDao(scheduleDao)
    val intakeDao = InMemoryIntakeDao()
    val tx = InMemoryTransactionRunner(medicationDao, scheduleDao)
    val clock = FakeClock(now)
    val timeZoneProvider = MovingTimeZoneProvider(zone)
    val medications = MedicationRepository(
      medicationDao,
      NoStockDao,
      ScheduleVersioning(scheduleDao),
      intakeDao,
      tx,
      FakeReminderScheduler(),
      clock,
    )
    val viewModelStore = ViewModelStore()
    try {
      TestHarness(
        testScope = this,
        viewModelStore = viewModelStore,
        medicationDao = medicationDao,
        intakeDao = intakeDao,
        clock = clock,
        timeZoneProvider = timeZoneProvider,
        medications = medications,
        unscheduled = UnscheduledIntakeRepository(intakeDao, medicationDao, tx, clock, timeZoneProvider),
      ).block()
    } finally {
      viewModelStore.clear()
    }
  }

  private class MovingTimeZoneProvider(var zone: TimeZone) : TimeZoneProvider {
    override fun current(): TimeZone = zone
  }

  private class TestHarness(
    val testScope: TestScope,
    val viewModelStore: ViewModelStore,
    val medicationDao: InMemoryMedicationDao,
    val intakeDao: InMemoryIntakeDao,
    val clock: FakeClock,
    val timeZoneProvider: MovingTimeZoneProvider,
    val medications: MedicationRepository,
    val unscheduled: UnscheduledIntakeRepository,
  ) {
    val noticeHolder = IntakeNoticeHolder()
    val effects = mutableListOf<IntakeEffect>()

    suspend fun addMedication(
      name: String,
      form: MedicationForm,
      unit: String,
      isAsNeeded: Boolean = false,
    ): Medication = medications.add(
      Medication(name = name, strength = "10 mg", form = form, unit = unit, isAsNeeded = isAsNeeded),
    )

    fun createViewModel(target: IntakeTarget): IntakeFormViewModel {
      val factory = viewModelFactory {
        initializer {
          IntakeFormViewModel(
            target = target,
            medicationRepository = medications,
            unscheduledIntakeRepository = unscheduled,
            noticeHolder = noticeHolder,
            clock = clock,
            timeZoneProvider = timeZoneProvider,
          )
        }
      }
      val viewModel = ViewModelProvider.create(viewModelStore, factory)[IntakeFormViewModel::class]
      testScope.backgroundScope.launch { viewModel.effects.collect { effects += it } }
      return viewModel
    }

    fun awaitForm(viewModel: IntakeFormViewModel): IntakeUiState.Form {
      testScope.runCurrent()
      return assertIs<IntakeUiState.Form>(viewModel.uiState.value)
    }
  }
}
