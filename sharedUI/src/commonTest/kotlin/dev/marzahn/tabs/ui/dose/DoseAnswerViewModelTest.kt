package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.logic.database.DoseRefColumns
import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import dev.marzahn.tabs.ui.test.SnoozeFixture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class DoseAnswerViewModelTest {

  private val timeZone = TimeZone.UTC
  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val nowInstant = LocalDateTime(2026, 12, 15, 8, 3).toInstant(timeZone)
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
  fun loadsEveryDoseDueAtTargetTimePreservingExistingAnswers() = withHarness {
    val firstRef = seedScheduledDose(
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      amount = "1",
    )
    val secondRef = seedScheduledDose(
      name = "Sampline",
      strength = "5 mg/5 ml",
      form = MedicationForm.Liquid,
      unit = "ml",
      amount = "2.5",
    )
    intakeRepository.record(
      Intake.Taken(
        medicationId = 1L,
        dose = firstRef,
        takenAt = nowInstant,
        amount = Amount.parse("1"),
        recordedAt = nowInstant,
      ),
    )

    val viewModel = createViewModel()
    testScope.runCurrent()

    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(2, active.items.size)
    assertEquals(1, active.remainingCount)
    assertEquals(LocalTime(8, 3), active.takenAt)
    assertTrue(active.isTakenAtNow)
    val firstAnswer = assertIs<DoseItemAnswer.Taken>(active.items[0].answer)
    assertEquals(LocalDateTime(2026, 12, 15, 8, 3), firstAnswer.takenAt)
    assertEquals(Amount.parse("1"), firstAnswer.amount)
    assertEquals(secondRef, active.items[1].doseRef)
    assertEquals(DoseItemAnswer.Unanswered, active.items[1].answer)
  }

  @Test
  fun takingADoseDefaultsToScheduledAmountAndCurrentTime() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(1L, recorded.medicationId)
    assertEquals(Amount.parse("1"), recorded.amount)
    assertEquals(nowInstant, recorded.takenAt)

    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(1, active.remainingCount)
  }

  @Test
  fun takingADoseUsesUserSetEarlierTimeAndCustomAmount() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onTimePickerChange(true)
    viewModel.onConfirmTakenTime(hour = 7, minute = 55)
    viewModel.onEditAmount(dose1)
    viewModel.onConfirmAmount(dose1, Amount.parse("0.5"))
    testScope.runCurrent()

    val beforeTake = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(LocalTime(7, 55), beforeTake.takenAt)
    assertFalse(beforeTake.isTakenAtNow)
    assertEquals(Amount.parse("0.5"), beforeTake.items[0].effectiveAmount)

    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(Amount.parse("0.5"), recorded.amount)
    assertEquals(LocalDateTime(2026, 12, 15, 7, 55).toInstant(timeZone), recorded.takenAt)
    assertEquals(nowInstant, recorded.recordedAt)
  }

  @Test
  fun acceptsBeforeMidnightTakenTimeWhenOpenedAfterMidnight() = withHarness(
    dueAt = LocalDateTime(2026, 12, 14, 23, 50),
    now = LocalDateTime(2026, 12, 15, 0, 5).toInstant(TimeZone.UTC),
  ) {
    val dose1 = seedScheduledDose(
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      amount = "1",
      due = LocalDateTime(2026, 12, 14, 23, 50),
    )
    seedScheduledDose(
      name = "Sampline",
      strength = "5 mg/5 ml",
      form = MedicationForm.Liquid,
      unit = "ml",
      amount = "2.5",
      due = LocalDateTime(2026, 12, 14, 23, 50),
    )
    val viewModel = createViewModel(due = LocalDateTime(2026, 12, 14, 23, 50))
    testScope.runCurrent()

    viewModel.onTimePickerChange(true)
    viewModel.onConfirmTakenTime(hour = 23, minute = 52)
    testScope.runCurrent()

    val picked = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertNull(picked.openDialog)
    assertFalse(picked.isTakenAtNow)
    assertEquals(LocalTime(23, 52), picked.takenAt)

    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(LocalDateTime(2026, 12, 14, 23, 52).toInstant(timeZone), recorded.takenAt)
    assertEquals(LocalDateTime(2026, 12, 15, 0, 5).toInstant(timeZone), recorded.recordedAt)
  }

  @Test
  fun reTakingExpandedTakenDoseKeepsRecordedAmountAndTime() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onConfirmTakenTime(hour = 7, minute = 55)
    viewModel.onConfirmAmount(dose1, Amount.parse("0.5"))
    viewModel.onTake(dose1)
    testScope.runCurrent()

    val freshViewModel = createViewModel()
    testScope.runCurrent()

    freshViewModel.onToggleExpanded(dose1)
    testScope.runCurrent()

    val expanded = assertIs<DoseAnswerContentState.Active>(freshViewModel.uiState.value.content)
    assertTrue(expanded.items[0].isExpanded)
    assertEquals(Amount.parse("0.5"), expanded.items[0].effectiveAmount)

    freshViewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(Amount.parse("0.5"), recorded.amount)
    assertEquals(LocalDateTime(2026, 12, 15, 7, 55).toInstant(timeZone), recorded.takenAt)
    assertEquals(nowInstant, recorded.recordedAt)
  }

  @Test
  fun settingTakenTimeAfterNowIsRejectedWithError() = withHarness {
    seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onTimePickerChange(true)
    viewModel.onConfirmTakenTime(hour = 8, minute = 4)
    testScope.runCurrent()

    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(DoseAnswerDialog.TakenTime(isLaterThanNow = true), active.openDialog)
    assertTrue(active.isTakenAtNow)
    assertEquals(LocalTime(8, 3), active.takenAt)
  }

  @Test
  fun takingOneDoseAndSkippingAnotherTransitionsToAllAnswered() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    val dose2 = seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onTake(dose1)
    testScope.runCurrent()
    assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)

    viewModel.onSkip(dose2)
    testScope.runCurrent()

    val byRef = intakeRepository.getAll().associateBy { it.dose }
    assertIs<Intake.Taken>(byRef[dose1])
    val skipped = assertIs<Intake.Skipped>(byRef[dose2])
    assertEquals(2L, skipped.medicationId)
    assertEquals(nowInstant, skipped.skippedAt)
    assertIs<DoseAnswerContentState.AllAnswered>(viewModel.uiState.value.content)
  }

  @Test
  fun rapidConcurrentActionsAreSerializedWithoutLosingAnAnswer() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    val dose2 = seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onTake(dose1)
    viewModel.onSkip(dose2)
    testScope.runCurrent()

    val byRef = intakeRepository.getAll().associateBy { it.dose }
    assertIs<Intake.Taken>(byRef[dose1])
    assertIs<Intake.Skipped>(byRef[dose2])
    assertIs<DoseAnswerContentState.AllAnswered>(viewModel.uiState.value.content)
  }

  @Test
  fun aSecondTapBeforeTheFirstAnswerShowsChangesNothing() = withHarness {
    val dose = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Demoxil", "250 mg", MedicationForm.Capsule, "capsule", "1")
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onSkip(dose)
    viewModel.onTake(dose)
    testScope.runCurrent()

    assertIs<Intake.Skipped>(intakeRepository.getAll().single())
  }

  @Test
  fun takeAllRecordsOnlyUnansweredDosesWithConfiguredTimeAndAmounts() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    val dose2 = seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val dose3 = seedScheduledDose("Demoxil", "250 mg", MedicationForm.Capsule, "capsule", "1")
    val earlierTake = LocalDateTime(2026, 12, 15, 8, 1).toInstant(timeZone)
    intakeRepository.record(
      Intake.Taken(
        medicationId = 1L,
        dose = dose1,
        takenAt = earlierTake,
        amount = Amount.parse("1"),
        recordedAt = earlierTake,
      ),
    )
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onConfirmTakenTime(hour = 8, minute = 2)
    viewModel.onConfirmAmount(dose2, Amount.parse("5"))
    viewModel.onTakeAll()
    testScope.runCurrent()

    val byRef = intakeRepository.getAll().associateBy { it.dose }
    assertEquals(earlierTake, assertIs<Intake.Taken>(byRef[dose1]).takenAt)
    val taken2 = assertIs<Intake.Taken>(byRef[dose2])
    assertEquals(Amount.parse("5"), taken2.amount)
    assertEquals(LocalDateTime(2026, 12, 15, 8, 2).toInstant(timeZone), taken2.takenAt)
    assertEquals(nowInstant, taken2.recordedAt)
    val taken3 = assertIs<Intake.Taken>(byRef[dose3])
    assertEquals(Amount.parse("1"), taken3.amount)
    assertEquals(LocalDateTime(2026, 12, 15, 8, 2).toInstant(timeZone), taken3.takenAt)
    assertEquals(nowInstant, taken3.recordedAt)
    assertIs<DoseAnswerContentState.AllAnswered>(viewModel.uiState.value.content)
  }

  @Test
  fun tappingAnsweredRowExpandsToChangeAnswerBetweenTakenAndSkipped() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    intakeRepository.record(
      Intake.Taken(
        medicationId = 1L,
        dose = dose1,
        takenAt = nowInstant,
        amount = Amount.parse("1"),
        recordedAt = nowInstant,
      ),
    )
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onToggleExpanded(dose1)
    testScope.runCurrent()
    val expanded = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertTrue(expanded.items[0].isExpanded)

    viewModel.onSkip(dose1)
    testScope.runCurrent()
    val updated = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertFalse(updated.items[0].isExpanded)
    assertEquals(DoseItemAnswer.Skipped, updated.items[0].answer)
    assertIs<Intake.Skipped>(intakeRepository.getAll().single())
  }

  @Test
  fun openingAlreadyAnsweredReminderShowsAllAnsweredImmediately() = withHarness {
    val dose = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    intakeRepository.record(
      Intake.Skipped(
        medicationId = 1L,
        dose = dose,
        skippedAt = nowInstant,
      ),
    )

    val viewModel = createViewModel()
    testScope.runCurrent()

    assertIs<DoseAnswerContentState.AllAnswered>(viewModel.uiState.value.content)
  }

  @Test
  fun emptyAndLoadErrorStatesAreHandledCleanly() = withHarness {
    val emptyViewModel = createViewModel()
    testScope.runCurrent()
    assertEquals(DoseAnswerContentState.Empty, emptyViewModel.uiState.value.content)

    medicationDao.failReads = true
    val failingViewModel = createViewModel()
    testScope.runCurrent()
    assertEquals(DoseAnswerContentState.Error, failingViewModel.uiState.value.content)
  }

  @Test
  fun failedWriteReportsWriteErrorAndKeepsLoadedList() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    intakeDao.writeFailure = IllegalStateException("disk full")
    viewModel.onTake(dose1)
    testScope.runCurrent()

    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(2, active.items.size)
    assertEquals(2, active.remainingCount)
    val failed = viewModel.uiState.value.failedAnswers.single()

    viewModel.onFailedAnswersSaid(listOf(failed))
    testScope.runCurrent()
    assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(emptyList(), viewModel.uiState.value.failedAnswers)
  }

  @Test
  fun pickingCurrentMinuteOverwritesEarlierRecordedTakenTimeOnExpandedRow() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    intakeRepository.record(
      Intake.Taken(
        medicationId = 1L,
        dose = dose1,
        takenAt = LocalDateTime(2026, 12, 15, 7, 55).toInstant(timeZone),
        amount = Amount.parse("1"),
        recordedAt = nowInstant,
      ),
    )
    val viewModel = createViewModel()
    testScope.runCurrent()

    viewModel.onToggleExpanded(dose1)
    viewModel.onTimePickerChange(true)
    viewModel.onConfirmTakenTime(hour = 8, minute = 3)
    testScope.runCurrent()

    val beforeTake = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(LocalTime(8, 3), beforeTake.takenAt)
    assertTrue(beforeTake.isTakenAtNow)

    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(LocalDateTime(2026, 12, 15, 8, 3).toInstant(timeZone), recorded.takenAt)
  }

  @Test
  fun refreshFailureAfterSuccessfulWriteUpdatesListWithoutWriteError() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    medicationDao.failReads = true
    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(dose1, recorded.dose)
    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(emptyList(), viewModel.uiState.value.failedAnswers)
    assertEquals(1, active.remainingCount)
    assertIs<DoseItemAnswer.Taken>(active.items[0].answer)
  }

  @Test
  fun confirmingAmountDuringInFlightWriteIsPreservedAfterWriteCompletes() = withHarness {
    val dose1 = seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    seedScheduledDose("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", "2.5")
    val viewModel = createViewModel()
    testScope.runCurrent()

    val gate = CompletableDeferred<Unit>()
    gatedIntakeDao.writeGate = gate
    viewModel.onTake(dose1)
    testScope.runCurrent()

    viewModel.onConfirmAmount(dose1, Amount.parse("2"))
    gate.complete(Unit)
    gatedIntakeDao.writeGate = null
    testScope.runCurrent()

    val afterFirst = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(Amount.parse("2"), afterFirst.items[0].effectiveAmount)

    viewModel.onToggleExpanded(dose1)
    viewModel.onTake(dose1)
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertEquals(Amount.parse("2"), recorded.amount)
  }

  @Test
  fun initLoadsOnceAndResumeRefreshesCurrentClockTimeAndDoses() = withHarness {
    seedScheduledDose("Examplin", "10 mg", MedicationForm.Tablet, "tablet", "1")
    val viewModel = createViewModel()
    testScope.runCurrent()
    assertEquals(1, medicationDao.getAllCalls)

    clock.current = LocalDateTime(2026, 12, 15, 8, 7).toInstant(timeZone)
    viewModel.onResume()
    testScope.runCurrent()

    assertEquals(2, medicationDao.getAllCalls)
    val active = assertIs<DoseAnswerContentState.Active>(viewModel.uiState.value.content)
    assertEquals(LocalTime(8, 7), active.takenAt)
    assertTrue(active.isTakenAtNow)
  }

  private fun withHarness(
    dueAt: LocalDateTime = this.dueAt,
    now: Instant = this.nowInstant,
    block: suspend TestHarness.() -> Unit,
  ) = runTest(testDispatcher) {
    val harness = TestHarness(
      testScope = this,
      defaultDueAt = dueAt,
      clock = FakeClock(now),
      timeZone = timeZone,
    )
    harness.block()
  }

  private class TestHarness(
    val testScope: TestScope,
    private val defaultDueAt: LocalDateTime,
    val clock: FakeClock,
    private val timeZone: TimeZone,
  ) {
    val scheduleDao = InMemoryScheduleDao()
    private val rawMedicationDao = InMemoryMedicationDao(scheduleDao)
    val medicationDao = CountingMedicationDao(rawMedicationDao)
    val intakeDao = InMemoryIntakeDao()
    val gatedIntakeDao = GatedIntakeDao(intakeDao)
    private val tx = ScreenWrites(InMemoryTransactionRunner(rawMedicationDao, scheduleDao), lastRestoreId = 0)
    private val timeZoneProvider = TimeZoneProvider { timeZone }
    private val scheduler = object : ReminderScheduler {
      override suspend fun reschedule() = Unit
      override val exactAlarmsAllowed: Boolean = true
    }
    private val versioning = ScheduleVersioning(scheduleDao)
    val scheduleRepository = ScheduleRepository(
      scheduleDao,
      versioning,
      medicationDao,
      tx,
      scheduler,
      FakeClock(Instant.fromEpochMilliseconds(0L)),
      timeZoneProvider,
    )
    val medicationRepository = MedicationRepository(
      medicationDao,
      NoStockDao,
      versioning,
      gatedIntakeDao,
      tx,
      scheduler,
      clock,
    )
    val intakeRepository = IntakeRepository(tx, gatedIntakeDao, scheduleDao, scheduler, clock, timeZoneProvider)
    val doses = Doses(
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      intakeRepository = intakeRepository,
      clock = clock,
      timeZoneProvider = TimeZoneProvider { timeZone },
    )

    suspend fun seedScheduledDose(
      name: String,
      strength: String?,
      form: MedicationForm,
      unit: String,
      amount: String,
      due: LocalDateTime = defaultDueAt,
    ): DoseRef {
      val medication = medicationRepository.add(
        Medication(name = name, strength = strength, form = form, unit = unit),
      )
      val schedule = scheduleRepository.add(
        medicationId = medication.id,
        times = listOf(ScheduleTime(time = due.time, amount = Amount.parse(amount))),
        dayPattern = DayPattern.Daily,
        startDate = due.date,
      )
      return DoseRef(scheduleId = schedule.id, scheduledAt = due)
    }

    fun createViewModel(due: LocalDateTime = defaultDueAt): DoseAnswerViewModel =
      DoseAnswerViewModel(
        dueAt = due,
        doses = doses,
        intakeRepository = intakeRepository,
        clock = clock,
        timeZoneProvider = timeZoneProvider,
        snooze = SnoozeFixture(doses, clock, timeZoneProvider, tx).doseAnswerSnooze(),
        screenWrites = tx,
        failedAnswers = FailedAnswers(intakeRepository, tx, TabsNavigator()),
      )
  }

  private class FakeClock(var current: Instant) : Clock {
    override fun now(): Instant = current
  }

  private class CountingMedicationDao(
    private val delegate: InMemoryMedicationDao,
  ) : MedicationDao by delegate {
    var failReads: Boolean = false
    var getAllCalls: Int = 0

    override suspend fun getAll(): List<MedicationEntity> {
      getAllCalls++
      if (failReads) error("Database read failed")
      return delegate.getAll()
    }

    override fun observeAll(): Flow<List<MedicationEntity>> = delegate.observeAll()
  }

  private class GatedIntakeDao(
    private val delegate: InMemoryIntakeDao,
  ) : IntakeDao by delegate {
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun upsertForDose(entity: IntakeEntity, dose: DoseRefColumns): Long {
      writeGate?.await()
      return delegate.upsertForDose(entity, dose)
    }
  }
}
