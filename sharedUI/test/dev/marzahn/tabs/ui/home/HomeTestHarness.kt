package dev.marzahn.tabs.ui.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.backup.FakeFilePicker
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.dose.FailedAnswers
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.firstrun.allGranted
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.SnoozeFixture
import dev.marzahn.tabs.ui.test.lowStocksWithoutTicks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.assertIs
import kotlin.time.Instant

internal val ScheduleStartDate = LocalDate(2026, 12, 1)

internal fun morningAnd(time: LocalTime): List<ScheduleTime> = listOf(
  ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
  ScheduleTime(time, Amount.parse("1")),
)

internal fun runHomeTest(
  dispatcher: TestDispatcher,
  initialNow: Instant,
  timeZone: TimeZone,
  block: suspend HomeTestHarness.() -> Unit,
) = runTest(dispatcher) {
  val harness = homeTestHarness(testScope = this, initialNow, timeZone)
  try {
    harness.block()
  } finally {
    harness.viewModelStore.clear()
  }
}

internal fun homeTestHarness(testScope: TestScope, initialNow: Instant, timeZone: TimeZone): HomeTestHarness {
  val scheduleDao = InMemoryScheduleDao()
  val medicationDao = InMemoryMedicationDao(scheduleDao)
  val intakeDao = InMemoryIntakeDao()
  val tx = ScreenWrites(InMemoryTransactionRunner(medicationDao, scheduleDao), lastRestoreId = 0)
  val clock = FakeClock(initialNow)
  val timeZoneProvider = TimeZoneProvider { timeZone }
  val scheduler = FakeReminderScheduler()
  val versioning = ScheduleVersioning(scheduleDao)
  val schedules = ScheduleRepository(scheduleDao, versioning, medicationDao, tx, scheduler, clock, timeZoneProvider)
  val stockDao = InMemoryStockDao()
  val medications = MedicationRepository(medicationDao, stockDao, versioning, intakeDao, tx, scheduler, clock)
  val intakes = IntakeRepository(tx, intakeDao, scheduleDao, scheduler, clock, timeZoneProvider)
  val stocks = StockRepository(medicationDao, stockDao, tx, clock)
  val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
  return HomeTestHarness(
    testScope = testScope,
    viewModelStore = ViewModelStore(),
    medicationDao = medicationDao,
    scheduleDao = scheduleDao,
    intakeDao = intakeDao,
    clock = clock,
    timeZone = timeZone,
    medications = medications,
    schedules = schedules,
    intakes = intakes,
    unscheduled = UnscheduledIntakeRepository(intakeDao, medicationDao, tx, clock, timeZoneProvider),
    doses = doses,
    stocks = stocks,
    lowStocks = lowStocksWithoutTicks(doses, stocks, tx, timeZoneProvider),
    repositoryReminders = scheduler,
    screenWrites = tx,
  )
}

internal class HomeTestHarness(
  val testScope: TestScope,
  val viewModelStore: ViewModelStore,
  val medicationDao: InMemoryMedicationDao,
  val scheduleDao: InMemoryScheduleDao,
  val intakeDao: InMemoryIntakeDao,
  val clock: FakeClock,
  val timeZone: TimeZone,
  val medications: MedicationRepository,
  val schedules: ScheduleRepository,
  val intakes: IntakeRepository,
  val unscheduled: UnscheduledIntakeRepository,
  val doses: Doses,
  val stocks: StockRepository,
  private val lowStocks: LowStocks,
  val repositoryReminders: FakeReminderScheduler,
  val screenWrites: ScreenWrites,
) {
  val timeZoneProvider = TimeZoneProvider { timeZone }
  val snooze = SnoozeFixture(doses, clock, timeZoneProvider, screenWrites)
  val navigator = TabsNavigator()
  val filePicker = FakeFilePicker()
  val restoreFileChooser = RestoreFileChooser(filePicker, navigator)
  val failedAnswers by lazy { FailedAnswers(intakes, screenWrites, navigator) }

  fun createViewModel(
    permissions: ReminderPermissions = FakeReminderPermissions(allGranted()),
    reminderScheduler: ReminderScheduler = FakeReminderScheduler(),
    deviceRestoreNotice: DeviceRestoreNotice = FakeDeviceRestoreNotice(),
  ): HomeViewModel {
    val factory = viewModelFactory {
      initializer {
        HomeViewModel(
          scheduleLoader = HomeScheduleLoader(
            medicationRepository = medications,
            scheduleRepository = schedules,
            intakeRepository = intakes,
            unscheduledIntakeRepository = unscheduled,
            doses = doses,
            lowStocks = lowStocks,
          ),
          intakeRepository = intakes,
          clock = clock,
          timeZoneProvider = timeZoneProvider,
          reminderPermissions = permissions,
          reminderScheduler = reminderScheduler,
          deviceRestoreNotice = deviceRestoreNotice,
          doseSheetSnooze = snooze.doseSheetSnooze(permissions),
          restoreFileChooser = restoreFileChooser,
        )
      }
    }
    return ViewModelProvider.create(viewModelStore, factory)[HomeViewModel::class]
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  fun awaitContent(viewModel: HomeViewModel): HomeUiState.Content {
    testScope.runCurrent()
    return assertIs<HomeUiState.Content>(viewModel.uiState.value)
  }

  suspend fun addScheduledMed(
    name: String,
    strength: String,
    form: MedicationForm,
    unit: String,
    times: List<ScheduleTime>,
    pattern: DayPattern,
  ): Medication {
    val med = medications.add(Medication(name = name, strength = strength, form = form, unit = unit))
    schedules.add(
      medicationId = med.id,
      times = times,
      dayPattern = pattern,
      startDate = ScheduleStartDate,
    )
    return med
  }

  suspend fun addDailyMed(name: String, times: List<ScheduleTime>): Medication {
    val now = clock.now
    clock.now = LocalDateTime(ScheduleStartDate, LocalTime(0, 0)).toInstant(timeZone)
    val med = addScheduledMed(
      name = name,
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      times = times,
      pattern = DayPattern.Daily,
    )
    clock.now = now
    return med
  }

  suspend fun addAsNeededMed(name: String): Medication = medications.add(
    Medication(name = name, strength = "200 mg", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
  )
}

internal class FakeDeviceRestoreNotice(
  backedUpAt: Instant? = null,
  private val closeFailure: Exception? = null,
) : DeviceRestoreNotice {
  override val backedUpAt = MutableStateFlow(backedUpAt)

  override suspend fun close() {
    backedUpAt.value = null
    closeFailure?.let { throw it }
  }
}
