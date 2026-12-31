package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body_as_needed_stock
import dev.marzahn.tabs.ui.resources.edit_medication_delete_dialog_body_stock
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private val TenLeft = StockLevel.Left(StockQuantity.of(Amount.parse("10")))

@OptIn(ExperimentalCoroutinesApi::class)
class EditMedicationViewModelTest {

  private val testDispatcher = StandardTestDispatcher()
  private val londonZone = TimeZone.of("Europe/London")
  private val fixedNow = Instant.parse("2026-03-10T12:00:00Z")

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun opensFilledWithSavedScheduledMedicationAndLocksStartedDate() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(18, 0), Amount.parse("1.5")),
      ),
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
      startDate = LocalDate(2026, 3, 1),
      endDate = LocalDate(2026, 4, 1),
    )

    val vm = harness.createViewModel(saved.medication.id)
    assertEquals(EditMedicationUiState.Loading, vm.uiState.value)
    advanceUntilIdle()

    val ready = assertIs<EditMedicationUiState.Ready>(vm.uiState.value)
    val form = ready.form
    assertEquals("Examplin", form.name)
    assertEquals("10 mg", form.strength)
    assertEquals(MedicationForm.Tablet, form.form)
    assertEquals("tablet", form.unit)
    assertFalse(form.isAsNeeded)
    assertFalse(form.isUnitLocked)
    assertTrue(form.isStartDateLocked)
    assertTrue(form.canDelete)
    assertFalse(form.hasUnsavedChanges)
    assertEquals(2, form.times.size)
    assertEquals(LocalTime(8, 0), form.times[0].time)
    assertEquals("", form.times[0].amountText)
    assertEquals(AmountFraction.Half, form.times[0].fraction)
    assertEquals(LocalTime(18, 0), form.times[1].time)
    assertEquals("1", form.times[1].amountText)
    assertEquals(AmountFraction.Half, form.times[1].fraction)
    assertEquals(DayPatternMode.SomeDays, form.dayPatternMode)
    assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), form.selectedWeekdays)
    assertEquals(LocalDate(2026, 3, 1), form.startDate)
    assertEquals(LocalDate(2026, 4, 1), form.endDate)
  }

  @Test
  fun opensFilledWithSavedAsNeededMedicationAndSavesDetailChanges() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.medicationRepository.add(
      Medication(
        name = "Samplex",
        strength = "200 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )

    val vm = harness.createViewModel(saved.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    val ready = assertIs<EditMedicationUiState.Ready>(vm.uiState.value)
    assertTrue(ready.form.isAsNeeded)

    vm.onEvent(AddMedicationEvent.NameChanged("Samplex Plus"))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Finished), effects)
    assertEquals("Samplex Plus", harness.medicationRepository.getById(saved.id)?.name)
    val notice = assertNotNull(harness.editNoticeHolder.latest)
    val savedKind = assertIs<EditMedicationNoticeKind.ChangedReminders>(notice.kind)
    assertEquals(EditAction.Saved, savedKind.action)
    assertEquals("Samplex Plus", savedKind.medicationName)
    assertNull(savedKind.nextDoseAt)
    collector.cancel()
  }

  @Test
  fun unitIsLockedWhenMedicationHasIntakesAndChangingFormKeepsUnitAndAmounts() = runTest(testDispatcher) {
    val harness = createHarness()
    harness.clock.now = Instant.parse("2026-03-10T07:00:00Z")
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    harness.clock.now = Instant.parse("2026-03-10T08:03:00Z")
    harness.intakeRepository.recordTakenForDose(
      dose = DoseRef(
        scheduleId = saved.schedule.id,
        scheduledAt = LocalDateTime(2026, 3, 10, 8, 0),
      ),
      medicationId = saved.medication.id,
      amount = Amount.parse("0.5"),
      takenAt = harness.clock.now,
      recordedAt = harness.clock.now,
    )
    harness.clock.now = fixedNow

    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()

    val initial = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertTrue(initial.isUnitLocked)
    assertFalse(initial.canDelete)

    vm.onEvent(AddMedicationEvent.UnitChanged("ml"))
    assertEquals("tablet", assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form.unit)

    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Capsule))
    val afterForm = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertEquals(MedicationForm.Capsule, afterForm.form)
    assertEquals("tablet", afterForm.unit)
    assertFalse(afterForm.unitChangedClearedAmounts)
    assertEquals(AmountFraction.Half, afterForm.times.single().fraction)
  }

  @Test
  fun changingUnitOrFormBeforeAnyIntakeClearsAmountsAndRequiresReEntry() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Demoxil", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Liquid))
    val cleared = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertEquals("ml", cleared.unit)
    assertTrue(cleared.unitChangedClearedAmounts)
    assertEquals("", cleared.times.single().amountText)
    assertNull(cleared.times.single().fraction)

    vm.onEvent(AddMedicationEvent.Save)
    val errored = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertTrue(errored.times.single().amountError)
    assertEquals(FormErrorTarget.Amount(0), errored.focusRequest?.target)

    vm.onEvent(AddMedicationEvent.AmountChanged(0, "2.5"))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals("ml", harness.medicationRepository.getById(saved.medication.id)?.unit)
    assertEquals(
      Amount.parse("2.5"),
      harness.scheduleRepository.getActiveForMedication(saved.medication.id)?.times?.single()?.amount,
    )
  }

  @Test
  fun editingSchedulePostsNextDoseAndReportsReminderFailureWhenSchedulerThrows() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    harness.reminderScheduler.rescheduleFailure = IllegalStateException("Alarm failure")

    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(18, 0)))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    val notice = assertNotNull(harness.editNoticeHolder.latest)
    val kind = assertIs<EditMedicationNoticeKind.ChangedReminders>(notice.kind)
    assertEquals(EditAction.Saved, kind.action)
    assertEquals("Examplin", kind.medicationName)
    assertEquals(LocalDateTime(2026, 3, 10, 18, 0), kind.nextDoseAt)
    assertFalse(kind.remindersUpdated)
  }

  @Test
  fun archiveUsesSavedNameDropsUnsavedChangesAndPostsArchivedNotice() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    val vm = harness.createViewModel(saved.medication.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.NameChanged("Unsaved Name"))
    vm.onEvent(AddMedicationEvent.RequestArchive)
    val pending = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertEquals(EditMedicationPendingAction.Archive, pending.pendingAction)
    assertEquals("Examplin", assertIs<MedicationFormMode.Edit>(pending.mode).savedMedication.name)

    vm.onEvent(AddMedicationEvent.ConfirmArchive)
    advanceUntilIdle()

    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Finished), effects)
    val archived = assertNotNull(harness.medicationRepository.getById(saved.medication.id))
    assertTrue(archived.isArchived)
    assertEquals("Examplin", archived.name)
    assertEquals(
      EditMedicationNoticeKind.ChangedReminders(EditAction.Archived,"Examplin"),
      harness.editNoticeHolder.latest?.kind,
    )
    collector.cancel()
  }

  @Test
  fun deleteConfirmsDeletesMedicationAndPostsDeletedNotice() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Demoxil", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )

    val vm = harness.createViewModel(saved.medication.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.RequestDelete)
    assertEquals(
      EditMedicationPendingAction.Delete,
      assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form.pendingAction,
    )

    vm.onEvent(AddMedicationEvent.ConfirmDelete)
    advanceUntilIdle()

    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Finished), effects)
    assertNull(harness.medicationRepository.getById(saved.medication.id))
    assertEquals(
      EditMedicationNoticeKind.ChangedReminders(EditAction.Deleted,"Demoxil"),
      harness.editNoticeHolder.latest?.kind,
    )
    collector.cancel()
  }

  @Test
  fun goneOnLoadOrBeforeSavePostsGoneNoticeAndClosesWithoutSaving() = runTest(testDispatcher) {
    val harness = createHarness()
    val med = harness.medicationRepository.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    val vm = harness.createViewModel(med.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    harness.medicationRepository.archive(med.id)
    vm.onEvent(AddMedicationEvent.NameChanged("Changed"))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Finished), effects)
    assertEquals(EditMedicationNoticeKind.Gone, harness.editNoticeHolder.latest?.kind)
    assertEquals("Samplex", harness.medicationRepository.getById(med.id)?.name)

    val vmOnMissing = harness.createViewModel(999L)
    val missingEffects = mutableListOf<EditMedicationEffect>()
    val missingCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vmOnMissing.effects.collect { missingEffects += it }
    }
    advanceUntilIdle()
    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Finished), missingEffects)
    assertEquals(EditMedicationNoticeKind.Gone, harness.editNoticeHolder.latest?.kind)
    collector.cancel()
    missingCollector.cancel()
  }

  @Test
  fun closeWithoutChangesDismissesImmediatelyAndWithChangesShowsDiscardDialog() = runTest(testDispatcher) {
    val harness = createHarness()
    val med = harness.medicationRepository.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    val vm = harness.createViewModel(med.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.RequestClose)
    advanceUntilIdle()
    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Dismissed), effects)

    vm.onEvent(AddMedicationEvent.NameChanged("Samplex 2"))
    vm.onEvent(AddMedicationEvent.RequestClose)
    assertTrue(assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form.showDiscardDialog)

    vm.onEvent(AddMedicationEvent.ConfirmDiscard)
    advanceUntilIdle()
    assertEquals(
      listOf<EditMedicationEffect>(EditMedicationEffect.Dismissed, EditMedicationEffect.Dismissed),
      effects,
    )
    collector.cancel()
  }

  @Test
  fun futureStartDateCanBeChangedAndSavedWhilePastEndDateIsRejected() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 20),
    )

    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()

    val ready = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertFalse(ready.isStartDateLocked)

    vm.onEvent(AddMedicationEvent.StartDateSelected(LocalDate(2026, 3, 22)))
    vm.onEvent(AddMedicationEvent.EndDateSelected(LocalDate(2026, 3, 9)))
    vm.onEvent(AddMedicationEvent.Save)
    val errored = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertEquals(EndDateError.BeforeToday, errored.endDateError)

    vm.onEvent(AddMedicationEvent.EndDateSelected(LocalDate(2026, 3, 30)))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    val updated = assertNotNull(harness.scheduleRepository.getActiveForMedication(saved.medication.id))
    assertEquals(LocalDate(2026, 3, 22), updated.startDate)
    assertEquals(LocalDate(2026, 3, 30), updated.endDate)
  }

  @Test
  fun readFailureShowsErrorStateAndCloseDismissesWithoutDiscardDialog() = runTest(testDispatcher) {
    val harness = createHarness(failReadOnGetById = true)
    val vm = harness.createViewModel(1L)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    assertEquals(EditMedicationUiState.Error, vm.uiState.value)
    vm.onEvent(AddMedicationEvent.RequestClose)
    advanceUntilIdle()
    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.Dismissed), effects)
    collector.cancel()
  }

  @Test
  fun archiveFinishesWhenReminderCleanupFails() = verifyCleanupFailure(archive = true)

  @Test
  fun deleteFinishesWhenReminderCleanupFails() = verifyCleanupFailure(archive = false)

  private fun verifyCleanupFailure(archive: Boolean) = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(18, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()
    harness.reminderScheduler.rescheduleFailure = IllegalStateException("Alarm failure")
    vm.onEvent(if (archive) AddMedicationEvent.RequestArchive else AddMedicationEvent.RequestDelete)
    vm.onEvent(if (archive) AddMedicationEvent.ConfirmArchive else AddMedicationEvent.ConfirmDelete)
    advanceUntilIdle()
    val remaining = harness.medicationRepository.getById(saved.medication.id)
    if (archive) assertTrue(assertNotNull(remaining).isArchived) else assertNull(remaining)
    assertEquals(EditMedicationEffect.Finished, vm.effects.first())
    val expected = if (archive) {
      EditMedicationNoticeKind.ChangedReminders(EditAction.Archived,"Examplin", remindersUpdated = false)
    } else {
      EditMedicationNoticeKind.ChangedReminders(EditAction.Deleted,"Examplin", remindersUpdated = false)
    }
    assertEquals(expected, harness.editNoticeHolder.latest?.kind)
  }

  @Test
  fun typingANewUnitClearsEveryAmountAndSavesADayPatternChange() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Demoxil", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 1),
    )
    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.UnitChanged("sachet"))
    val cleared = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertTrue(cleared.unitChangedClearedAmounts)
    assertTrue(cleared.times.all { it.amountText.isEmpty() && it.fraction == null })

    vm.onEvent(AddMedicationEvent.AmountChanged(cleared.times[0].id, "2"))
    vm.onEvent(AddMedicationEvent.AmountChanged(cleared.times[1].id, "1"))
    vm.onEvent(AddMedicationEvent.DayPatternSelected(DayPatternMode.SomeDays))
    vm.onEvent(AddMedicationEvent.WeekdayToggled(DayOfWeek.FRIDAY))
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    val schedule = assertNotNull(harness.scheduleRepository.getActiveForMedication(saved.medication.id))
    assertEquals("sachet", harness.medicationRepository.getById(saved.medication.id)?.unit)
    assertEquals(listOf(Amount.parse("2"), Amount.parse("1")), schedule.times.map { it.amount })
    assertEquals(DayPattern.Weekdays(setOf(DayOfWeek.FRIDAY)), schedule.dayPattern)
  }

  @Test
  fun anIntakeRecordedWhileOpenHidesDeleteInsteadOfFailing() = runTest(testDispatcher) {
    val harness = createHarness()
    harness.clock.now = Instant.parse("2026-03-10T07:00:00Z")
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 10),
    )
    harness.clock.now = fixedNow
    val vm = harness.createViewModel(saved.medication.id)
    val effects = mutableListOf<EditMedicationEffect>()
    val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.effects.collect { effects += it }
    }
    advanceUntilIdle()

    val openEditor = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()
    assertTrue(assertIs<EditMedicationUiState.Ready>(openEditor.uiState.value).form.canDelete)
    vm.onEvent(AddMedicationEvent.RequestDelete)
    harness.intakeRepository.recordTakenForDose(
      dose = DoseRef(saved.schedule.id, LocalDateTime(2026, 3, 10, 8, 0)),
      medicationId = saved.medication.id,
      amount = Amount.parse("1"),
      takenAt = fixedNow,
      recordedAt = harness.clock.now,
    )
    openEditor.onResume()
    vm.onEvent(AddMedicationEvent.ConfirmDelete)
    advanceUntilIdle()

    val form = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertFalse(assertIs<EditMedicationUiState.Ready>(openEditor.uiState.value).form.canDelete)
    assertFalse(form.canDelete)
    assertTrue(form.isUnitLocked)
    assertFalse(form.isSaving)
    assertTrue(effects.isEmpty())
    assertNotNull(harness.medicationRepository.getById(saved.medication.id))
    collector.cancel()
  }

  @Test
  fun startDateThatArrivesWhileOpenIsNoLongerChangeable() = runTest(testDispatcher) {
    val harness = createHarness()
    val saved = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 11),
    )
    val vm = harness.createViewModel(saved.medication.id)
    advanceUntilIdle()
    vm.onEvent(AddMedicationEvent.StartDateSelected(LocalDate(2026, 3, 12)))

    harness.clock.now = Instant.parse("2026-03-11T09:00:00Z")
    vm.onEvent(AddMedicationEvent.Save)
    advanceUntilIdle()

    val form = assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form
    assertTrue(form.isStartDateLocked)
    assertEquals(
      LocalDate(2026, 3, 11),
      harness.scheduleRepository.getActiveForMedication(saved.medication.id)?.startDate,
    )
  }

  @Test
  fun fieldEditsWhileSavingAreIgnored() = runTest(testDispatcher) {
    val harness = createHarness()
    val med = harness.medicationRepository.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val vm = harness.createViewModel(med.id)
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.NameChanged("Samplex Plus"))
    vm.onEvent(AddMedicationEvent.Save)
    vm.onEvent(AddMedicationEvent.NameChanged("Typed while saving"))
    assertEquals("Samplex Plus", assertIs<EditMedicationUiState.Ready>(vm.uiState.value).form.name)
    advanceUntilIdle()

    assertEquals("Samplex Plus", harness.medicationRepository.getById(med.id)?.name)
  }

  private val EditMedicationNoticeHolder.latest get() = notices.value.lastOrNull()

  @Test
  fun activeMedicationWithoutScheduleIsAReadErrorNotGone() = runTest(testDispatcher) {
    val harness = createHarness()
    val medication = harness.medicationRepository.add(
      Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
    )
    val vm = harness.createViewModel(medication.id)
    advanceUntilIdle()
    assertEquals(EditMedicationUiState.Error, vm.uiState.value)
    assertNull(harness.editNoticeHolder.latest)
  }

  @Test
  fun stockChangesShowInTheFormAndLeaveUnsavedChangesAlone() = runTest(testDispatcher) {
    val harness = createHarness()
    val medicationId = harness.addSamplex().id
    val vm = harness.createViewModel(medicationId)
    val effects = mutableListOf<EditMedicationEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.collect { effects += it } }
    advanceUntilIdle()
    vm.onEvent(AddMedicationEvent.NameChanged("Not saved yet"))
    vm.onEvent(AddMedicationEvent.OpenStock)

    harness.stockRepository.setCount(medicationId, TenLeft.quantity)
    advanceUntilIdle()
    assertEquals(TenLeft, vm.edit().stockLevel)
    vm.onEvent(AddMedicationEvent.OpenStock)

    harness.stockRepository.stop(medicationId)
    advanceUntilIdle()
    assertNull(vm.edit().stockLevel)
    assertEquals("Not saved yet", vm.form().name)
    assertEquals(listOf(EditMedicationEffect.SetStock, EditMedicationEffect.ShowStock), effects)
  }

  @Test
  fun stockCannotBeOpenedWhileTheUnitDiffersFromTheSavedOne() = runTest(testDispatcher) {
    val harness = createHarness()
    val vm = harness.createViewModel(harness.addSamplex().id)
    val effects = mutableListOf<EditMedicationEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.collect { effects += it } }
    advanceUntilIdle()

    vm.onEvent(AddMedicationEvent.UnitChanged("capsule"))
    vm.onEvent(AddMedicationEvent.OpenStock)
    assertTrue(vm.form().isUnitChanged)
    assertEquals(emptyList(), effects)

    vm.onEvent(AddMedicationEvent.UnitChanged("tablet "))
    vm.onEvent(AddMedicationEvent.OpenStock)
    assertFalse(vm.form().isUnitChanged)
    assertEquals(listOf<EditMedicationEffect>(EditMedicationEffect.SetStock), effects)
  }

  @Test
  fun unreadableStockIsAReadErrorButNeverTakesAFormAway() = runTest(testDispatcher) {
    val harness = createHarness()
    val medicationId = harness.addSamplex().id
    val openForm = harness.createViewModel(medicationId)
    advanceUntilIdle()
    openForm.onEvent(AddMedicationEvent.NameChanged("Not saved yet"))

    harness.stockDao.readFailure = IllegalStateException("unreadable")
    harness.stockRepository.setCount(medicationId, TenLeft.quantity)
    val newForm = harness.createViewModel(medicationId)
    advanceUntilIdle()

    assertEquals("Not saved yet", openForm.form().name)
    assertEquals(EditMedicationUiState.Error, newForm.uiState.value)
  }

  @Test
  fun deletingSaysWhatGoesWithTheMedication() {
    assertEquals(
      Res.string.edit_medication_delete_dialog_body,
      deleteDialogBody(isAsNeeded = true, hasStock = false),
    )
    assertEquals(
      Res.string.edit_medication_delete_dialog_body_stock,
      deleteDialogBody(isAsNeeded = false, hasStock = true),
    )
    assertEquals(
      Res.string.edit_medication_delete_dialog_body_as_needed_stock,
      deleteDialogBody(isAsNeeded = true, hasStock = true),
    )
  }

  private suspend fun EditHarness.addSamplex() = medicationRepository.add(
    Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
  )

  private fun EditMedicationViewModel.form() = assertIs<EditMedicationUiState.Ready>(uiState.value).form

  private fun EditMedicationViewModel.edit() = assertIs<MedicationFormMode.Edit>(form().mode)

  private fun createHarness(failReadOnGetById: Boolean = false): EditHarness {
    val scheduleDao = InMemoryScheduleDao()
    val baseMedicationDao = InMemoryMedicationDao(scheduleDao)
    val medicationDao: dev.marzahn.tabs.logic.database.MedicationDao = if (failReadOnGetById) {
      object : dev.marzahn.tabs.logic.database.MedicationDao by baseMedicationDao {
        override suspend fun getById(id: Long) = error("read failure")
      }
    } else {
      baseMedicationDao
    }
    val intakeDao = InMemoryIntakeDao()
    val stockDao = InMemoryStockDao()
    val tx = InMemoryTransactionRunner(baseMedicationDao, scheduleDao)
    val reminderScheduler = FakeReminderScheduler()
    val clock = FakeClock(fixedNow)
    val timeZoneProvider = TimeZoneProvider { londonZone }
    val versioning = ScheduleVersioning(scheduleDao)
    val scheduleRepository = ScheduleRepository(
      scheduleDao, versioning, medicationDao, tx, reminderScheduler, clock, timeZoneProvider,
    )
    val medicationRepository = MedicationRepository(
      medicationDao, stockDao, versioning, intakeDao, tx, reminderScheduler, clock,
    )
    val intakeRepository = IntakeRepository(
      tx, intakeDao, scheduleDao, reminderScheduler, clock, timeZoneProvider,
    )
    val medicationEditor = MedicationEditor(
      medicationDao, stockDao, scheduleDao, {}, versioning, intakeDao, tx, reminderScheduler, clock, timeZoneProvider,
    )
    val doses = Doses(medicationRepository, scheduleRepository, intakeRepository, clock, timeZoneProvider)
    return EditHarness(
      clock = clock,
      reminderScheduler = reminderScheduler,
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      intakeRepository = intakeRepository,
      medicationEditor = medicationEditor,
      stockDao = stockDao,
      stockRepository = StockRepository(medicationDao, stockDao, tx, clock),
      doses = doses,
      timeZoneProvider = timeZoneProvider,
      editNoticeHolder = EditMedicationNoticeHolder(),
    )
  }

  private class EditHarness(
    val clock: FakeClock,
    val reminderScheduler: FakeReminderScheduler,
    val medicationRepository: MedicationRepository,
    val scheduleRepository: ScheduleRepository,
    val intakeRepository: IntakeRepository,
    val medicationEditor: MedicationEditor,
    val stockDao: InMemoryStockDao,
    val stockRepository: StockRepository,
    val doses: Doses,
    val timeZoneProvider: TimeZoneProvider,
    val editNoticeHolder: EditMedicationNoticeHolder,
  ) {
    fun createViewModel(medicationId: Long): EditMedicationViewModel = EditMedicationViewModel(
      medicationId = medicationId,
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      medicationEditor = medicationEditor,
      stockRepository = stockRepository,
      doses = doses,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      editNoticeHolder = editNoticeHolder,
    )
  }
}
