package dev.marzahn.tabs.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.home.DoseSheetController
import dev.marzahn.tabs.ui.home.HomeDoseItem
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import dev.marzahn.tabs.ui.test.SnoozeFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

  private val testDispatcher = StandardTestDispatcher()
  private val utc = TimeZone.UTC

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun withFixture(
    now: Instant = Instant.parse("2026-12-15T13:05:00Z"),
    block: suspend Fixture.() -> Unit,
  ) = runTest(testDispatcher) {
    val clock = FakeClock(now)
    val scheduler = FakeReminderScheduler()
    val timeZoneProvider = TimeZoneProvider { utc }
    val schedDao = InMemoryScheduleDao()
    val medDao = InMemoryMedicationDao(schedDao)
    val intakeDao = InMemoryIntakeDao()
    val tx = ScreenWrites(InMemoryTransactionRunner(medDao, schedDao), lastRestoreId = 0)
    val versioning = ScheduleVersioning(schedDao)
    val scheduleRepo = ScheduleRepository(schedDao, versioning, medDao, tx, scheduler, clock, timeZoneProvider)
    val medRepo = MedicationRepository(medDao, NoStockDao, versioning, intakeDao, tx, scheduler, clock)
    val intakeRepo = IntakeRepository(tx, intakeDao, schedDao, scheduler, clock, timeZoneProvider)
    val unscheduledRepo = UnscheduledIntakeRepository(intakeDao, medDao, tx, clock, timeZoneProvider)
    val doses = Doses(medRepo, scheduleRepo, intakeRepo, clock, timeZoneProvider)
    val history = History(doses, medRepo, intakeRepo, unscheduledRepo, clock, timeZoneProvider)
    val fixture = Fixture(
      testScope = this,
      clock = clock,
      medDao = medDao,
      intakeDao = intakeDao,
      medications = medRepo,
      schedules = scheduleRepo,
      intakes = intakeRepo,
      unscheduled = unscheduledRepo,
      doses = doses,
      history = history,
      timeZoneProvider = timeZoneProvider,
      screenWrites = tx,
    )
    try {
      fixture.block()
    } finally {
      fixture.clearViewModels()
    }
  }

  @Test
  fun emptyHistoryShowsNoGroupsAndDisablesNavigation() = withFixture {
    val viewModel = createViewModel()
    val content = contentState(viewModel)

    assertEquals(HistoryTab.ByDay, content.selectedTab)
    assertEquals(LocalDate(2026, 12, 15), content.selectedDate)
    assertEquals(LocalDate(2026, 12, 15), content.minDate)
    assertNull(content.earliestDate)
    assertFalse(content.canGoPrevious)
    assertFalse(content.canGoNext)
    assertTrue(content.dayGroups.isEmpty())
    assertTrue(content.adherenceItems.isEmpty())
  }

  @Test
  fun showsDayGroupsWithDosesStatesUnscheduledIntakesAndArchivedMedications() = withFixture(
    now = Instant.parse("2026-12-08T06:00:00Z"),
  ) {
    addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1", LocalDate(2026, 12, 8))
    val placebrin = addDailyMedication("Placebrin", "1 mg", LocalTime(21, 0), "0.5", LocalDate(2026, 12, 8))
    val samplex = medications.add(
      Medication(
        name = "Samplex",
        strength = "200 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )

    clock.now = Instant.parse("2026-12-08T11:15:00Z")
    unscheduled.record(samplex.id, UnscheduledIntakeEntry(Amount.parse("2"), clock.now, clock.now, utc))

    clock.now = Instant.parse("2026-12-08T21:04:00Z")
    val placebrinDose = doses.forDate(LocalDate(2026, 12, 8), utc)
      .single { it.dose.medication.id == placebrin.id }
    intakes.recordTakenForDose(placebrinDose.dose.ref, placebrin.id, Amount.parse("0.5"), clock.now, clock.now)

    clock.now = Instant.parse("2026-12-09T09:00:00Z")
    medications.archive(placebrin.id)

    clock.now = Instant.parse("2026-12-10T10:00:00Z")
    val viewModel = createViewModel()
    val todayContent = contentState(viewModel)
    assertEquals(LocalDate(2026, 12, 8), todayContent.earliestDate)
    assertEquals(LocalDate(2026, 12, 8), todayContent.minDate)
    assertTrue(todayContent.canGoPrevious)
    assertFalse(todayContent.canGoNext)

    viewModel.selectDate(LocalDate(2026, 12, 8))
    val dec8 = contentState(viewModel)
    assertFalse(dec8.canGoPrevious)
    assertTrue(dec8.canGoNext)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(11, 15), LocalTime(21, 0)), dec8.dayGroups.map { it.time })

    val missedEntry = assertIs<HistoryEntry.ScheduledDose>(dec8.dayGroups[0].entries.single())
    assertEquals(DoseDisplayState.Missed, missedEntry.state)
    assertTrue(missedEntry.canOpenSheet)

    val unscheduledEntry = assertIs<HistoryEntry.Unscheduled>(dec8.dayGroups[1].entries.single())
    assertEquals("Samplex", unscheduledEntry.medication.name)
    assertFalse(dec8.dayGroups[1].hasDueDose)

    val archivedTaken = assertIs<HistoryEntry.ScheduledDose>(dec8.dayGroups[2].entries.single())
    assertTrue(archivedTaken.dose.medication.isArchived)
    assertIs<DoseDisplayState.Taken>(archivedTaken.state)
    assertFalse(archivedTaken.canOpenSheet)
  }

  @Test
  fun emptyDayBetweenRecordedDaysShowsNoGroupsAndKeepsArrowsEnabled() = withFixture(
    now = Instant.parse("2026-12-07T06:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(2),
      startDate = LocalDate(2026, 12, 7),
    )

    clock.now = Instant.parse("2026-12-09T10:00:00Z")
    val viewModel = createViewModel()
    viewModel.selectDate(LocalDate(2026, 12, 8))
    val dec8 = contentState(viewModel)

    assertEquals(LocalDate(2026, 12, 8), dec8.selectedDate)
    assertTrue(dec8.dayGroups.isEmpty())
    assertTrue(dec8.canGoPrevious)
    assertTrue(dec8.canGoNext)
  }

  @Test
  fun stepsTakenBeforeADayIsLoadedEndOnTheDayLastAskedFor() = withFixture(
    now = Instant.parse("2026-12-05T06:00:00Z"),
  ) {
    addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1", LocalDate(2026, 12, 5))
    clock.now = Instant.parse("2026-12-09T10:00:00Z")
    val viewModel = createViewModel()
    contentState(viewModel)

    repeat(3) { viewModel.stepDay(-1) }
    assertEquals(LocalDate(2026, 12, 6), contentState(viewModel).selectedDate)

    repeat(5) { viewModel.stepDay(-1) }
    viewModel.stepDay(1)
    assertEquals(LocalDate(2026, 12, 6), contentState(viewModel).selectedDate)
  }

  @Test
  fun marksMissedDoseTakenOnPastDayAndPersistsClearableStateAcrossViewModels() = withFixture(
    now = Instant.parse("2026-12-08T06:00:00Z"),
  ) {
    val examplin = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 8),
    )

    clock.now = Instant.parse("2026-12-10T10:00:00Z")
    val viewModel = createViewModel()
    viewModel.selectDate(LocalDate(2026, 12, 8))
    val dec8 = contentState(viewModel)
    val missedEntry = assertIs<HistoryEntry.ScheduledDose>(dec8.dayGroups.single().entries.single())

    viewModel.openMissedSheet(missedEntry)
    val markSheet = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertFalse(markSheet.isToday)
    assertEquals(LocalDate(2026, 12, 8), markSheet.doseDate)
    assertEquals(LocalDate(2026, 12, 8), markSheet.selectedDate)
    assertEquals(LocalTime(8, 0), markSheet.selectedTime)
    assertFalse(markSheet.isLaterThanNow)

    viewModel.selectSheetDate(LocalDate(2026, 12, 10))
    viewModel.selectSheetTime(LocalTime(12, 0))
    val laterSheet = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertTrue(laterSheet.isLaterThanNow)

    viewModel.selectSheetDate(LocalDate(2026, 12, 8))
    viewModel.selectSheetTime(LocalTime(8, 40))
    val validSheet = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertFalse(validSheet.isLaterThanNow)
    viewModel.markMissedAsTaken()
    val afterMark = contentState(viewModel)
    assertNull(afterMark.missedSheet)
    val takenEntry = assertIs<HistoryEntry.ScheduledDose>(afterMark.dayGroups.single().entries.single())
    val takenState = assertIs<DoseDisplayState.Taken>(takenEntry.state)
    assertTrue(takenState.recordedAfterMissed)
    assertTrue(takenEntry.canOpenSheet)

    val reopenedViewModel = createViewModel("reopened")
    reopenedViewModel.selectDate(LocalDate(2026, 12, 8))
    val reopenedDec8 = contentState(reopenedViewModel)
    val reopenedEntry = assertIs<HistoryEntry.ScheduledDose>(reopenedDec8.dayGroups.single().entries.single())
    val reopenedState = assertIs<DoseDisplayState.Taken>(reopenedEntry.state)
    assertTrue(reopenedState.recordedAfterMissed)
    assertTrue(reopenedEntry.canOpenSheet)

    reopenedViewModel.openMissedSheet(reopenedEntry)
    val recordedSheet = assertIs<MissedDoseSheetState.RecordedAfterMissed>(
      contentState(reopenedViewModel).missedSheet,
    )
    assertEquals(LocalDate(2026, 12, 8), recordedSheet.doseDate)

    reopenedViewModel.clearMissedAnswer()
    val afterClear = contentState(reopenedViewModel)
    assertNull(afterClear.missedSheet)
    val restoredMissed = assertIs<HistoryEntry.ScheduledDose>(afterClear.dayGroups.single().entries.single())
    assertEquals(DoseDisplayState.Missed, restoredMissed.state)
  }

  @Test
  fun missedDoseMarkedTakenFromTodayBeforeMissedAtStaysClearableInHistory() = withFixture(
    now = Instant.parse("2026-12-15T06:00:00Z"),
  ) {
    val examplin = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(9, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )

    clock.now = Instant.parse("2026-12-15T10:00:00Z")
    val eightAmDose = doses
      .forDate(LocalDate(2026, 12, 15), utc)
      .single { it.dose.scheduledAt.time == LocalTime(8, 0) }
    val todaySheet = DoseSheetController(
      intakeRepository = intakes,
      snooze = SnoozeFixture(doses, clock, timeZoneProvider, screenWrites).doseSheetSnooze(),
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      scope = testScope,
    )
    todaySheet.open(
      HomeDoseItem(
        dose = eightAmDose.dose,
        state = DoseDisplayState.Missed,
        isYesterday = false,
      ),
    )
    todaySheet.selectTakenTime(LocalTime(8, 10))
    todaySheet.confirmTake()
    testScope.runCurrent()

    val viewModel = createViewModel("after-today-mark")
    val content = contentState(viewModel)
    val eightAmEntry = assertIs<HistoryEntry.ScheduledDose>(
      content.dayGroups.first { it.time == LocalTime(8, 0) }.entries.single(),
    )
    val takenState = assertIs<DoseDisplayState.Taken>(eightAmEntry.state)
    assertTrue(takenState.recordedAfterMissed)
    assertTrue(eightAmEntry.canOpenSheet)

    viewModel.openMissedSheet(eightAmEntry)
    assertIs<MissedDoseSheetState.RecordedAfterMissed>(contentState(viewModel).missedSheet)

    viewModel.clearMissedAnswer()
    val afterClear = contentState(viewModel)
    val restored = assertIs<HistoryEntry.ScheduledDose>(
      afterClear.dayGroups.first { it.time == LocalTime(8, 0) }.entries.single(),
    )
    assertEquals(DoseDisplayState.Missed, restored.state)
  }

  @Test
  fun minuteTickTransitionsComingToDueToMissedAndRollsTodayPastMidnight() = withFixture(
    now = Instant.parse("2026-12-15T07:59:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = Instant.parse("2026-12-15T00:00:00Z")
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )
    clock.now = Instant.parse("2026-12-15T07:59:00Z")

    val viewModel = createViewModel()
    val before = contentState(viewModel)
    val beforeEntry = assertIs<HistoryEntry.ScheduledDose>(before.dayGroups.single().entries.single())
    assertEquals(DoseDisplayState.Coming, beforeEntry.state)

    clock.now = Instant.parse("2026-12-15T08:00:00Z")
    testScope.advanceTimeBy(1.minutes)
    val atEight = contentState(viewModel)
    val dueEntry = assertIs<HistoryEntry.ScheduledDose>(atEight.dayGroups.single().entries.single())
    assertEquals(DoseDisplayState.Due, dueEntry.state)

    clock.now = Instant.parse("2026-12-16T00:00:00Z")
    testScope.advanceTimeBy(1.minutes)
    val afterMidnight = contentState(viewModel)
    assertEquals(LocalDate(2026, 12, 16), afterMidnight.today)
    assertEquals(LocalDate(2026, 12, 16), afterMidnight.selectedDate)

    viewModel.selectDate(LocalDate(2026, 12, 15))
    val previousDay = contentState(viewModel)
    val missedEntry = assertIs<HistoryEntry.ScheduledDose>(previousDay.dayGroups.single().entries.single())
    assertEquals(DoseDisplayState.Missed, missedEntry.state)
  }

  @Test
  fun missedSheetReStampsNowOnMinuteTickAndStaysWithinCurrentMinute() = withFixture(
    now = Instant.parse("2026-12-15T06:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(9, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )

    clock.now = Instant.parse("2026-12-15T10:00:00Z")
    val viewModel = createViewModel("sheet-tick")
    val initial = contentState(viewModel)
    val missedEntry = assertIs<HistoryEntry.ScheduledDose>(
      initial.dayGroups.first { it.time == LocalTime(8, 0) }.entries.single(),
    )

    viewModel.openMissedSheet(missedEntry)
    val opened = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertEquals(LocalTime(10, 0), opened.selectedTime)
    assertTrue(opened.isNow)
    assertFalse(opened.isLaterThanNow)

    viewModel.selectSheetTime(LocalTime(10, 1))
    val ahead = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertTrue(ahead.isLaterThanNow)
    assertFalse(ahead.isNow)

    clock.now = Instant.parse("2026-12-15T10:00:45Z")
    viewModel.selectSheetTime(LocalTime(10, 1))
    val stillSameMinute = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertTrue(stillSameMinute.isLaterThanNow)

    clock.now = Instant.parse("2026-12-15T10:01:00Z")
    testScope.advanceTimeBy(1.minutes)
    val afterTick = assertIs<MissedDoseSheetState.MarkTaken>(contentState(viewModel).missedSheet)
    assertEquals(LocalTime(10, 1), afterTick.selectedTime)
    assertFalse(afterTick.isLaterThanNow)
    assertTrue(afterTick.isNow)

    val tappedAt = Instant.parse("2026-12-15T10:02:00.050Z")
    clock.now = tappedAt
    viewModel.markMissedAsTaken()
    contentState(viewModel)
    val saved = assertIs<Intake.Taken>(intakes.getAll().single())
    assertEquals(tappedAt to tappedAt, saved.takenAt to saved.recordedAt)
  }

  @Test
  fun adherenceTabListsScheduledMedicationsIncludingSinglePeriodEmptyAndUncountedCard() = withFixture(
    now = Instant.parse("2026-12-01T06:00:00Z"),
  ) {
    val examplin = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
      endDate = LocalDate(2026, 12, 3),
    )
    val testorin = medications.add(
      Medication(name = "Testorin", strength = "20 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = testorin.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )
    medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    clock.now = Instant.parse("2026-12-01T08:05:00Z")
    val dec1Dose = doses.forDate(LocalDate(2026, 12, 1), utc).single()
    intakes.recordTakenForDose(dec1Dose.dose.ref, examplin.id, Amount.parse("1"), clock.now, recordedAt = clock.now)

    clock.now = Instant.parse("2026-12-02T08:05:00Z")
    val dec2Dose = doses.forDate(LocalDate(2026, 12, 2), utc).single()
    intakes.record(
      Intake.Skipped(medicationId = examplin.id, dose = dec2Dose.dose.ref, skippedAt = clock.now),
    )

    clock.now = Instant.parse("2026-12-15T10:00:00Z")
    val viewModel = createViewModel()
    viewModel.selectTab(HistoryTab.Adherence)
    val content = contentState(viewModel)

    assertEquals(HistoryTab.Adherence, content.selectedTab)
    assertEquals(listOf("Examplin", "Testorin"), content.adherenceItems.map { it.medication.name })

    val examplinItem = content.adherenceItems[0]
    assertTrue(examplinItem.hasAnyCountable)
    assertEquals(0, examplinItem.last7Days.countable)
    assertEquals(1, examplinItem.last30Days.taken)
    assertEquals(1, examplinItem.last30Days.skipped)
    assertEquals(1, examplinItem.last30Days.missed)

    val testorinItem = content.adherenceItems[1]
    assertFalse(testorinItem.hasAnyCountable)
  }

  @Test
  fun readFailureEmitsErrorAndWriteFailureSetsWriteErrorId() = withFixture {
    medDao.failObserve = true
    val failingVm = createViewModel("failing")
    testScope.runCurrent()
    assertEquals(HistoryUiState.Error, failingVm.uiState.value)
    medDao.failObserve = false

    clock.now = Instant.parse("2026-12-08T06:00:00Z")
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 8),
    )
    clock.now = Instant.parse("2026-12-09T10:00:00Z")
    val vm = createViewModel("write")
    vm.selectDate(LocalDate(2026, 12, 8))
    val entry = assertIs<HistoryEntry.ScheduledDose>(contentState(vm).dayGroups.single().entries.single())
    vm.openMissedSheet(entry)
    contentState(vm)

    intakeDao.writeFailure = IllegalStateException("disk full")
    vm.markMissedAsTaken()
    val afterError = contentState(vm)
    assertNotNull(afterError.writeErrorId)
    assertNotNull(afterError.missedSheet)

    vm.clearWriteError()
    assertNull(contentState(vm).writeErrorId)
  }

  private class Fixture(
    val testScope: TestScope,
    val clock: FakeClock,
    val medDao: InMemoryMedicationDao,
    val intakeDao: InMemoryIntakeDao,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val unscheduled: UnscheduledIntakeRepository,
    val doses: Doses,
    val history: History,
    val timeZoneProvider: TimeZoneProvider,
    val screenWrites: ScreenWrites,
  ) {
    private val viewModelStore = ViewModelStore()

    fun createViewModel(key: String = "default"): HistoryViewModel {
      val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
          HistoryViewModel(
            history = history,
            medicationRepository = medications,
            scheduleRepository = schedules,
            intakeRepository = intakes,
            clock = clock,
            timeZoneProvider = timeZoneProvider,
          ) as T
      }
      return ViewModelProvider.create(viewModelStore, factory)[key, HistoryViewModel::class]
    }

    fun contentState(viewModel: HistoryViewModel): HistoryUiState.Content {
      testScope.runCurrent()
      return assertIs<HistoryUiState.Content>(viewModel.uiState.value)
    }

    suspend fun addDailyMedication(
      name: String,
      strength: String,
      time: LocalTime,
      amount: String,
      startDate: LocalDate,
    ): Medication {
      val med = medications.add(
        Medication(name = name, strength = strength, form = MedicationForm.Tablet, unit = "tablet"),
      )
      schedules.add(
        medicationId = med.id,
        times = listOf(ScheduleTime(time, Amount.parse(amount))),
        dayPattern = DayPattern.Daily,
        startDate = startDate,
      )
      return med
    }

    fun clearViewModels() {
      viewModelStore.clear()
    }
  }
}
