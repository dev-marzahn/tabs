package dev.marzahn.tabs.ui.medications

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.lowStocksWithoutTicks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.onEach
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
class MedicationsViewModelTest {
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
  fun startsInLoadingStateBeforeFirstEmission() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val viewModel = harness.createViewModel()

    assertEquals(MedicationsUiState.Loading, viewModel.uiState.value)
  }

  @Test
  fun emitsEmptyContentWhenNoMedicationsExist() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val viewModel = harness.createViewModel()

    val content = awaitContent(viewModel)

    assertTrue(content.isEmpty)
    assertTrue(content.active.isEmpty())
    assertTrue(content.archived.isEmpty())
  }

  @Test
  fun activeAndArchivedMedicationsAreSortedByNameWithSchedulesAndArchivedDates() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-01-15T12:00:00Z"))
    harness.addScheduled("Testorin", "20 mg", MedicationForm.Capsule, "capsule", LocalTime(8, 0))
    harness.addAsNeeded("Samplex", "200 mg", MedicationForm.Tablet, "tablet")
    harness.addScheduled("Demoxil", "250 mg", MedicationForm.Capsule, "capsule", LocalTime(13, 0))
    val sampline = harness.addScheduled("Sampline", "5 mg/5 ml", MedicationForm.Liquid, "ml", LocalTime(9, 0))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))

    harness.clock.now = Instant.parse("2026-02-02T10:00:00Z")
    harness.medicationRepository.archive(sampline.id)
    harness.clock.now = Instant.parse("2026-03-20T10:00:00Z")
    harness.medicationRepository.archive(placebrin.id)

    val viewModel = harness.createViewModel()
    val content = awaitContent(viewModel)

    assertFalse(content.isEmpty)
    assertEquals(listOf("Demoxil", "Samplex", "Testorin"), content.active.map { it.medication.name })
    assertIs<ActiveMedicationSchedule.Scheduled>(content.active[0].schedule)
    assertEquals(ActiveMedicationSchedule.AsNeeded, content.active[1].schedule)
    assertIs<ActiveMedicationSchedule.Scheduled>(content.active[2].schedule)

    assertEquals(listOf("Placebrin", "Sampline"), content.archived.map { it.medication.name })
    assertEquals(
      listOf(LocalDate(2026, 3, 20), LocalDate(2026, 2, 2)),
      content.archived.map { it.archivedDate },
    )
  }

  @Test
  fun stockShowsOnActiveAndArchivedMedicationsAndFollowsChanges() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val samplex = harness.addAsNeeded("Samplex", null, MedicationForm.Tablet, "tablet")
    val placebrin = harness.addAsNeeded("Placebrin", null, MedicationForm.Tablet, "tablet")
    harness.stockRepository.setCount(placebrin.id, StockQuantity.ZERO)
    harness.medicationRepository.archive(placebrin.id)
    val viewModel = harness.createViewModel()

    val before = awaitContent(viewModel)
    assertNull(before.active.single().stockLevel)
    assertEquals(StockLevel.NoneLeft, before.archived.single().stockLevel)

    val ten = StockQuantity.of(Amount.parse("10"))
    harness.stockRepository.setCount(samplex.id, ten)
    assertEquals(StockLevel.Left(ten), awaitContent(viewModel).active.single().stockLevel)
  }

  @Test
  fun stockIsLowOnlyOnActiveMedicationsUntilARefill() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val samplex = harness.addAsNeeded("Samplex", null, MedicationForm.Tablet, "tablet")
    val placebrin = harness.addAsNeeded("Placebrin", null, MedicationForm.Tablet, "tablet")
    listOf(samplex, placebrin).forEach { harness.stockRepository.setCount(it.id, StockQuantity.ZERO) }
    harness.medicationRepository.archive(placebrin.id)
    val viewModel = harness.createViewModel()

    val before = awaitContent(viewModel)
    assertTrue(before.active.single().isStockLow)
    assertFalse(before.archived.single().isStockLow)

    harness.stockRepository.addRefill(samplex.id, Amount.parse("1"))
    assertFalse(awaitContent(viewModel).active.single().isStockLow)
  }

  @Test
  fun aFailedLowStockReadKeepsTheListAndIsTriedAgain() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val samplex = harness.addAsNeeded("Samplex", null, MedicationForm.Tablet, "tablet")
    harness.stockRepository.setCount(samplex.id, StockQuantity.ZERO)
    harness.intakeDao.readFailure = IllegalStateException("database read failed")
    val viewModel = harness.createViewModel()
    assertFalse(awaitContent(viewModel).active.single().isStockLow)

    harness.intakeDao.readFailure = null
    advanceTimeBy(1.minutes)

    assertTrue(awaitContent(viewModel).active.single().isStockLow)
  }

  @Test
  fun aMedicationKnownToBeLowStaysMarkedUntilAReadWorksAgain() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val samplex = harness.addAsNeeded("Samplex", null, MedicationForm.Tablet, "tablet")
    harness.stockRepository.setCount(samplex.id, StockQuantity.ZERO)
    val viewModel = harness.createViewModel()
    assertTrue(awaitContent(viewModel).active.single().isStockLow)

    harness.intakeDao.readFailure = IllegalStateException("database read failed")
    harness.addAsNeeded("Placebrin", null, MedicationForm.Tablet, "tablet")

    assertEquals(
      mapOf("Placebrin" to false, "Samplex" to true),
      awaitContent(viewModel).active.associate { it.medication.name to it.isStockLow },
    )

    harness.intakeDao.readFailure = null
    harness.stockRepository.addRefill(samplex.id, Amount.parse("1"))
    advanceTimeBy(1.minutes)
    assertTrue(awaitContent(viewModel).active.none { it.isStockLow })
  }

  @Test
  fun archiveKeepsListLiveWhenScheduleChangeArrivesBeforeMedicationChange() = runTest(testDispatcher) {
    val releaseArchive = CompletableDeferred<Unit>()
    val harness = MedicationsTestHarness(releaseArchive = releaseArchive)
    val medication = harness.addScheduled("Examplin", null, MedicationForm.Tablet, "tablet", LocalTime(8, 0))
    val viewModel = harness.createViewModel()
    assertEquals(medication.id, awaitContent(viewModel).active.single().medication.id)

    harness.medicationRepository.archive(medication.id)
    runCurrent()
    releaseArchive.complete(Unit)
    val archived = awaitContent(viewModel).archived.single().medication
    assertEquals(medication.id, archived.id)

    viewModel.restore(archived)
    assertEquals(medication.id, awaitContent(viewModel).active.single().medication.id)
  }

  @Test
  fun aMedicationArchivedOnAnotherScreenKeepsItsPlaceUntilTheListIsInFront() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val examplin = harness.addAsNeeded("Examplin", null, MedicationForm.Tablet, "tablet")
    val demoxil = harness.addAsNeeded("Demoxil", null, MedicationForm.Tablet, "tablet")
    val samplex = harness.addAsNeeded("Samplex", null, MedicationForm.Tablet, "tablet")
    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.showInFront(false)
    runCurrent()
    harness.medicationRepository.archive(examplin.id)
    harness.medicationRepository.delete(demoxil.id)

    val behind = awaitContent(viewModel)
    assertEquals(listOf(examplin.id, samplex.id), behind.active.map { it.medication.id })
    assertTrue(behind.archived.isEmpty())

    viewModel.showInFront(true)
    val inFront = awaitContent(viewModel)
    assertEquals(listOf(samplex.id), inFront.active.map { it.medication.id })
    assertEquals(listOf(examplin.id), inFront.archived.map { it.medication.id })
  }

  @Test
  fun onlyArchivedMedicationsShowsArchivedSectionWithoutEmptyState() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    harness.medicationRepository.archive(placebrin.id)

    val viewModel = harness.createViewModel()
    val content = awaitContent(viewModel)

    assertFalse(content.isEmpty)
    assertTrue(content.active.isEmpty())
    assertEquals(listOf("Placebrin"), content.archived.map { it.medication.name })
  }

  @Test
  fun restoreScheduledMedicationMovesItToActiveReschedulesRemindersAndEmitsNextDose() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    harness.medicationRepository.archive(placebrin.id)
    val callsBeforeRestore = harness.reminderScheduler.rescheduleCalls

    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")
    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(placebrin)
    runCurrent()

    val content = awaitContent(viewModel)
    assertEquals(listOf("Placebrin"), content.active.map { it.medication.name })
    assertTrue(content.archived.isEmpty())
    assertIs<ActiveMedicationSchedule.Scheduled>(content.active.single().schedule)
    assertEquals(callsBeforeRestore + 1, harness.reminderScheduler.rescheduleCalls)

    val notice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals("Placebrin", notice.medicationName)
    assertEquals(
      RestoreOutcome.Scheduled(LocalDateTime(2026, 3, 25, 21, 0)),
      notice.outcome,
    )
  }

  @Test
  fun restorePastEndDateMedicationEmitsScheduleEndedNotice() = verifyPastEndDateRestore()

  @Test
  fun pastEndDateTakesPrecedenceOverReminderFailure() =
    verifyPastEndDateRestore(IllegalStateException("alarm manager failed"))

  private fun verifyPastEndDateRestore(reminderFailure: IllegalStateException? = null) = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-01T07:00:00Z"))
    val placebrin = harness.addScheduled(
      name = "Placebrin",
      strength = "1 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      time = LocalTime(21, 0),
      startDate = LocalDate(2026, 3, 1),
      endDate = LocalDate(2026, 3, 10),
    )
    harness.clock.now = Instant.parse("2026-03-05T12:00:00Z")
    harness.medicationRepository.archive(placebrin.id)
    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")
    harness.reminderScheduler.rescheduleFailure = reminderFailure

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(placebrin)
    runCurrent()

    val notice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals("Placebrin", notice.medicationName)
    assertEquals(RestoreOutcome.ScheduleEnded, notice.outcome)
    assertNull(harness.doses.nextDoseFor(placebrin.id))
  }

  @Test
  fun restoreAfterLastTimeOnEndDateKeepsMedicationActiveAndShowsScheduleEnded() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val medication = harness.addScheduled(
      "Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(8, 0),
      endDate = LocalDate(2026, 3, 25),
    )
    harness.medicationRepository.archive(medication.id)
    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")
    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(medication)

    assertEquals(medication.id, awaitContent(viewModel).active.single().medication.id)
    assertEquals(RestoreOutcome.ScheduleEnded, viewModel.restoreNotice.value?.outcome)
  }

  @Test
  fun restoreAsNeededMedicationMovesItToActiveWithoutReschedulingAndEmitsAsNeededNotice() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val samplex = harness.addAsNeeded("Samplex", "200 mg", MedicationForm.Tablet, "tablet")
    harness.medicationRepository.archive(samplex.id)
    val callsBeforeRestore = harness.reminderScheduler.rescheduleCalls

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(samplex)
    runCurrent()

    val content = awaitContent(viewModel)
    assertEquals(listOf("Samplex"), content.active.map { it.medication.name })
    assertEquals(callsBeforeRestore, harness.reminderScheduler.rescheduleCalls)

    val notice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals("Samplex", notice.medicationName)
    assertEquals(RestoreOutcome.AsNeeded, notice.outcome)
  }

  @Test
  fun restoreWhenReminderSchedulingFailsKeepsMedicationRestoredAndAllowsRetry() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    harness.medicationRepository.archive(placebrin.id)
    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")
    harness.reminderScheduler.rescheduleFailure = IllegalStateException("alarm manager failed")

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(placebrin)
    runCurrent()

    val content = awaitContent(viewModel)
    assertEquals(listOf("Placebrin"), content.active.map { it.medication.name })
    val failedNotice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals(RestoreOutcome.ReminderFailed, failedNotice.outcome)

    assertFalse(viewModel.retryReminderScheduling(placebrin.id))

    harness.reminderScheduler.rescheduleFailure = null
    assertTrue(viewModel.retryReminderScheduling(placebrin.id))
    runCurrent()
    assertEquals(
      RestoreOutcome.Scheduled(LocalDateTime(2026, 3, 25, 21, 0)),
      viewModel.restoreNotice.value?.outcome,
    )

    viewModel.dismissRestoreNotice(failedNotice.id)
    runCurrent()
    assertNull(viewModel.restoreNotice.value)
  }

  @Test
  fun emitsErrorStateWhenMedicationObservationFails() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    harness.medicationDao.failObserve = true

    val viewModel = harness.createViewModel()
    runCurrent()

    assertEquals(MedicationsUiState.Error, viewModel.uiState.value)
  }

  @Test
  fun unansweredReminderFailureIsKeptWhenAnotherMedicationIsRestored() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    val samplex = harness.addAsNeeded("Samplex", "200 mg", MedicationForm.Tablet, "tablet")
    harness.medicationRepository.archive(placebrin.id)
    harness.medicationRepository.archive(samplex.id)
    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")
    harness.reminderScheduler.rescheduleFailure = IllegalStateException("alarm manager failed")

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(placebrin)
    runCurrent()

    val failedNotice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals("Placebrin", failedNotice.medicationName)
    assertIs<RestoreOutcome.ReminderFailed>(failedNotice.outcome)

    viewModel.restore(samplex)
    runCurrent()

    assertEquals(failedNotice, viewModel.restoreNotice.value)

    viewModel.dismissRestoreNotice(failedNotice.id)
    runCurrent()
    val queuedNotice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals("Samplex", queuedNotice.medicationName)
    assertEquals(RestoreOutcome.AsNeeded, queuedNotice.outcome)
  }

  @Test
  fun nextDoseReadFailureAfterRestoreKeepsListAndSaysTheNextDoseCannotBeShown() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    harness.medicationRepository.archive(placebrin.id)
    harness.clock.now = Instant.parse("2026-03-25T12:00:00Z")

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    harness.intakeDao.readFailure = IllegalStateException("database read failed")
    viewModel.restore(placebrin)

    assertEquals(listOf("Placebrin"), awaitContent(viewModel).active.map { it.medication.name })
    assertEquals(RestoreOutcome.NextDoseUnavailable, viewModel.restoreNotice.value?.outcome)
    harness.intakeDao.readFailure = null
  }

  @Test
  fun restoreWithoutAnArchivedScheduleLeavesItArchivedAndSaysRestoreFailed() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness()
    val medication = harness.medicationRepository.add(
      Medication(name = "Placebrin", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = false),
    )
    harness.medicationRepository.archive(medication.id)
    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(medication)

    val content = awaitContent(viewModel)
    assertEquals(listOf("Placebrin"), content.archived.map { it.medication.name })
    assertTrue(content.restoringIds.isEmpty())
    assertEquals(RestoreOutcome.RestoreFailed, viewModel.restoreNotice.value?.outcome)
    assertTrue(assertNotNull(harness.medicationRepository.getById(medication.id)).isArchived)
  }

  @Test
  fun restoringAlreadyActiveMedicationSaysRestoreFailedInsteadOfReminderFailure() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    viewModel.restore(placebrin)

    val content = awaitContent(viewModel)
    assertEquals(listOf("Placebrin"), content.active.map { it.medication.name })
    assertEquals(RestoreOutcome.RestoreFailed, viewModel.restoreNotice.value?.outcome)
    assertTrue(content.restoringIds.isEmpty())
  }

  @Test
  fun restoreAfterMidnightUsesCurrentClockDateForNotice() = runTest(testDispatcher) {
    val harness = MedicationsTestHarness(now = Instant.parse("2026-03-20T12:00:00Z"))
    val placebrin = harness.addScheduled("Placebrin", "1 mg", MedicationForm.Tablet, "tablet", LocalTime(21, 0))
    harness.medicationRepository.archive(placebrin.id)
    harness.clock.now = Instant.parse("2026-03-25T23:55:00Z")

    val viewModel = harness.createViewModel()
    awaitContent(viewModel)

    harness.clock.now = Instant.parse("2026-03-26T00:05:00Z")
    viewModel.restore(placebrin)
    runCurrent()

    val notice = assertNotNull(viewModel.restoreNotice.value)
    assertEquals(LocalDate(2026, 3, 26), notice.noticeDate)
    assertEquals(RestoreOutcome.Scheduled(LocalDateTime(2026, 3, 26, 21, 0)), notice.outcome)
  }

  private fun TestScope.awaitContent(viewModel: MedicationsViewModel): MedicationsUiState.Content {
    runCurrent()
    return assertIs<MedicationsUiState.Content>(viewModel.uiState.value)
  }
}

private class MedicationsTestHarness(
  now: Instant = Instant.parse("2026-12-15T09:00:00Z"),
  timeZone: TimeZone = TimeZone.UTC,
  releaseArchive: CompletableDeferred<Unit>? = null,
) {
  val clock = FakeClock(now)
  val timeZoneProvider = TimeZoneProvider { timeZone }
  val reminderScheduler = FakeReminderScheduler()
  val scheduleDao = InMemoryScheduleDao()
  val medicationDao = InMemoryMedicationDao(scheduleDao)
  val intakeDao = InMemoryIntakeDao()
  private val stockDao = InMemoryStockDao()
  private val transactionRunner = InMemoryTransactionRunner(medicationDao, scheduleDao)
  val stockRepository = StockRepository(medicationDao, stockDao, transactionRunner, clock)
  private val versioning = ScheduleVersioning(scheduleDao)

  val medicationRepository = MedicationRepository(
    medicationDao = object : MedicationDao by medicationDao {
      override fun observeAll() = medicationDao.observeAll().onEach { rows ->
        if (rows.any { it.archivedAtEpochMillis != null }) releaseArchive?.await()
      }
    },
    stockDao = stockDao,
    scheduleVersioning = versioning,
    intakeDao = intakeDao,
    transactionRunner = transactionRunner,
    reminderScheduler = reminderScheduler,
    clock = clock,
  )

  val scheduleRepository = ScheduleRepository(
    scheduleDao = scheduleDao,
    scheduleVersioning = versioning,
    medicationDao = medicationDao,
    transactionRunner = transactionRunner,
    reminderScheduler = reminderScheduler,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
  )

  val intakeRepository = IntakeRepository(
    transactionRunner = transactionRunner,
    intakeDao = intakeDao,
    scheduleDao = scheduleDao,
    reminderScheduler = reminderScheduler,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
  )

  val doses = Doses(
    medicationRepository = medicationRepository,
    scheduleRepository = scheduleRepository,
    intakeRepository = intakeRepository,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
  )

  fun createViewModel(): MedicationsViewModel = MedicationsViewModel(
    medicationRepository = medicationRepository,
    stockRepository = stockRepository,
    lowStocks = lowStocksWithoutTicks(doses, stockRepository, transactionRunner, timeZoneProvider),
    doses = doses,
    reminderScheduler = reminderScheduler,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
  )

  suspend fun addScheduled(
    name: String,
    strength: String?,
    form: MedicationForm,
    unit: String,
    time: LocalTime,
    startDate: LocalDate = LocalDate(2026, 3, 1),
    endDate: LocalDate? = null,
  ): Medication = scheduleRepository.addMedicationWithSchedule(
    medication = Medication(
      name = name,
      strength = strength,
      form = form,
      unit = unit,
      isAsNeeded = false,
    ),
    times = listOf(ScheduleTime(time, Amount.parse("1"))),
    dayPattern = DayPattern.Daily,
    startDate = startDate,
    endDate = endDate,
  ).medication

  suspend fun addAsNeeded(
    name: String,
    strength: String?,
    form: MedicationForm,
    unit: String,
  ): Medication = medicationRepository.add(
    Medication(
      name = name,
      strength = strength,
      form = form,
      unit = unit,
      isAsNeeded = true,
    ),
  )
}
