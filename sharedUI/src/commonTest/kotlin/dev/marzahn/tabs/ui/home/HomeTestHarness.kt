package dev.marzahn.tabs.ui.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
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
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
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
  val scheduleDao = InMemoryScheduleDao()
  val medicationDao = InMemoryMedicationDao(scheduleDao)
  val intakeDao = InMemoryIntakeDao()
  val tx = InMemoryTransactionRunner(medicationDao, scheduleDao)
  val clock = FakeClock(initialNow)
  val timeZoneProvider = TimeZoneProvider { timeZone }
  val scheduler = FakeReminderScheduler()
  val versioning = ScheduleVersioning(scheduleDao)
  val schedules = ScheduleRepository(scheduleDao, versioning, medicationDao, tx, scheduler, clock, timeZoneProvider)
  val medications = MedicationRepository(medicationDao, NoStockDao, versioning, intakeDao, tx, scheduler, clock)
  val intakes = IntakeRepository(tx, intakeDao, scheduleDao, scheduler, clock, timeZoneProvider)
  val viewModelStore = ViewModelStore()
  try {
    HomeTestHarness(
      testScope = this,
      viewModelStore = viewModelStore,
      medicationDao = medicationDao,
      intakeDao = intakeDao,
      clock = clock,
      timeZone = timeZone,
      medications = medications,
      schedules = schedules,
      intakes = intakes,
      unscheduled = UnscheduledIntakeRepository(intakeDao, medicationDao, tx, clock, timeZoneProvider),
      doses = Doses(medications, schedules, intakes, clock, timeZoneProvider),
      repositoryReminders = scheduler,
    ).block()
  } finally {
    viewModelStore.clear()
  }
}

internal class HomeTestHarness(
  val testScope: TestScope,
  val viewModelStore: ViewModelStore,
  val medicationDao: InMemoryMedicationDao,
  val intakeDao: InMemoryIntakeDao,
  val clock: FakeClock,
  val timeZone: TimeZone,
  val medications: MedicationRepository,
  val schedules: ScheduleRepository,
  val intakes: IntakeRepository,
  val unscheduled: UnscheduledIntakeRepository,
  val doses: Doses,
  val repositoryReminders: FakeReminderScheduler,
) {
  fun createViewModel(
    permissions: ReminderPermissions = FakeReminderPermissions(grantedState()),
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
          ),
          intakeRepository = intakes,
          clock = clock,
          timeZoneProvider = TimeZoneProvider { timeZone },
          reminderPermissions = permissions,
          reminderScheduler = reminderScheduler,
          deviceRestoreNotice = deviceRestoreNotice,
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

  private fun grantedState() = ReminderPermissionState(
    notificationsRequired = false,
    notificationsGranted = true,
    exactAlarmsRequired = false,
    exactAlarmsGranted = true,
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

internal class FakeReminderPermissions(
  var state: ReminderPermissionState,
  var nextNotificationResult: Boolean = false,
) : ReminderPermissions {
  var requestNotificationsCalls: Int = 0
  var openNotificationSettingsCalls: Int = 0
  var openExactAlarmSettingsCalls: Int = 0
  var notificationListener: ((Boolean) -> Unit)? = null

  override fun currentState(): ReminderPermissionState = state

  override fun requestNotifications() {
    requestNotificationsCalls++
    if (nextNotificationResult) {
      state = state.copy(notificationsGranted = true)
    }
    notificationListener?.invoke(nextNotificationResult)
  }

  override fun setNotificationResultListener(listener: ((Boolean) -> Unit)?) {
    notificationListener = listener
  }

  override fun openNotificationSettings() {
    openNotificationSettingsCalls++
  }

  override fun openExactAlarmSettings() {
    openExactAlarmSettingsCalls++
  }
}
