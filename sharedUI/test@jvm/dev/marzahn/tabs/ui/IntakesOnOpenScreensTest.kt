package dev.marzahn.tabs.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.di.logicModule
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ReminderSnooze
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.backup.FakeFilePicker
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.history.HistoryEntry
import dev.marzahn.tabs.ui.history.HistoryUiState
import dev.marzahn.tabs.ui.history.HistoryViewModel
import dev.marzahn.tabs.ui.history.historyUiModule
import dev.marzahn.tabs.ui.home.FakeDeviceRestoreNotice
import dev.marzahn.tabs.ui.home.HomeBody
import dev.marzahn.tabs.ui.home.HomeUiState
import dev.marzahn.tabs.ui.home.HomeViewModel
import dev.marzahn.tabs.ui.home.homeUiModule
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.snooze.snoozeUiModule
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.FakeReminderSnooze
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.koin.dsl.bind
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val SCHEDULED_MEDICATION = 1L
private const val AS_NEEDED_MEDICATION = 2L

@OptIn(ExperimentalCoroutinesApi::class)
class IntakesOnOpenScreensTest {
  private val now = Instant.parse("2026-12-15T13:05:00Z")
  private val clock = FakeClock(Instant.parse("2026-10-01T06:00:00Z"))
  private val koinApp = koinApplication {
    modules(logicModule, homeUiModule, snoozeUiModule, historyUiModule, phoneModule())
  }
  private val koin = koinApp.koin
  private val database = koin.get<TabsDatabase>()
  private val unscheduled = koin.get<UnscheduledIntakeRepository>()
  private val openScreens = mutableListOf<ViewModel>()

  @BeforeTest
  fun addMedications() = runBlocking {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    koin.get<ScheduleRepository>().addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 10, 1),
    )
    koin.get<MedicationRepository>().add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    clock.now = now
  }

  @AfterTest
  fun closeTabs() = runBlocking {
    openScreens.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
    database.close()
    koinApp.close()
    Dispatchers.resetMain()
  }

  @Test
  fun bothScreensOpenAndFollowChangesWithoutReadingAnIntakeFromBeforeTheDaysTheyShowOrCount() = runBlocking {
    writeUnreadableAnswer(scheduledAt = "2026-09-20T08:00")
    val today = openToday()
    val history = openHistory()
    awaitUnscheduledAmounts(today, history)

    unscheduled.record(AS_NEEDED_MEDICATION, entry("1"))

    val changedHistory = awaitUnscheduledAmounts(today, history, "1")
    assertEquals(LocalDate(2026, 9, 20), changedHistory.earliestDate)
  }

  @Test
  fun bothOpenScreensSayWhenAnIntakeTheyShowCannotBeRead() = runBlocking<Unit> {
    val today = openToday()
    val history = openHistory()
    today.awaitState { it is HomeUiState.Content }
    history.awaitState { it is HistoryUiState.Content }

    writeUnreadableAnswer(scheduledAt = "2026-12-15T08:00")

    today.awaitState { it == HomeUiState.Error }
    history.awaitState { it == HistoryUiState.Error }
  }

  @Test
  fun bothOpenScreensFollowAnIntakeThatIsRecordedChangedRemovedAndReplaced() = runBlocking<Unit> {
    val today = openToday()
    val history = openHistory()
    awaitUnscheduledAmounts(today, history)

    val recorded = unscheduled.record(AS_NEEDED_MEDICATION, entry("1"))
    awaitUnscheduledAmounts(today, history, "1")

    unscheduled.update(recorded.id, entry("2"))
    awaitUnscheduledAmounts(today, history, "2")

    unscheduled.delete(recorded.id)
    awaitUnscheduledAmounts(today, history)

    unscheduled.record(AS_NEEDED_MEDICATION, entry("3"))
    awaitUnscheduledAmounts(today, history, "3")

    replaceEveryIntakeWithOneOf("4")
    awaitUnscheduledAmounts(today, history, "4")
  }

  private fun openToday() = koin.get<HomeViewModel>().also(openScreens::add).uiState

  private fun openHistory() = koin.get<HistoryViewModel>().also(openScreens::add).uiState

  private fun entry(amount: String) =
    UnscheduledIntakeEntry(Amount.parse(amount), takenAt = now, recordedAt = now, TimeZone.UTC)

  private suspend fun writeUnreadableAnswer(scheduledAt: String) = database.useWriterConnection {
    it.execSQL(
      """
      INSERT INTO intakes (medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis)
      VALUES ($SCHEDULED_MEDICATION, (SELECT id FROM schedules), '$scheduledAt', 'Unreadable', 0)
      """.trimIndent(),
    )
  }

  private suspend fun replaceEveryIntakeWithOneOf(amount: String) = database.useWriterConnection { connection ->
    connection.immediateTransaction {
      execSQL("DELETE FROM intakes")
      execSQL(
        """
        INSERT INTO intakes (medication_id, kind, recorded_at_epoch_millis, amount)
        VALUES ($AS_NEEDED_MEDICATION, 'Taken', ${now.toEpochMilliseconds()}, '$amount')
        """.trimIndent(),
      )
    }
  }

  private fun phoneModule() = module {
    single<RoomDatabase.Builder<TabsDatabase>> { Room.inMemoryDatabaseBuilder<TabsDatabase>() }
    single { ScreenWrites(get<RoomTransactionRunner>(), lastRestoreId = 0) } bind TransactionRunner::class
    single<ReminderScheduler> { FakeReminderScheduler() }
    single<ReminderSnooze> { FakeReminderSnooze(get(), get(), get(), get()) }
    single<Clock> { clock }
    single { TimeZoneProvider { TimeZone.UTC } }
    single<DeviceRestoreNotice> { FakeDeviceRestoreNotice() }
    single { RestoreFileChooser(FakeFilePicker(), TabsNavigator()) }
    single<ReminderPermissions> {
      FakeReminderPermissions(
        ReminderPermissionState(
          notificationsRequired = false,
          notificationsGranted = true,
          exactAlarmsRequired = false,
          exactAlarmsGranted = true,
        ),
      )
    }
  }
}

private suspend fun <T> StateFlow<T>.awaitState(isExpected: (T) -> Boolean): T =
  withTimeout(10.seconds) { first(isExpected) }

private suspend fun awaitUnscheduledAmounts(
  today: StateFlow<HomeUiState>,
  history: StateFlow<HistoryUiState>,
  vararg amounts: String,
): HistoryUiState.Content {
  val expected = amounts.map(Amount::parse)
  today.awaitState { it.unscheduledAmounts() == expected }
  return history.awaitState { it.unscheduledAmounts() == expected } as HistoryUiState.Content
}

private fun HomeUiState.unscheduledAmounts(): List<Amount>? =
  ((this as? HomeUiState.Content)?.body as? HomeBody.Schedule)
    ?.groups
    ?.flatMap { group -> group.unscheduledIntakes.map { it.intake.amount } }

private fun HistoryUiState.unscheduledAmounts(): List<Amount>? =
  (this as? HistoryUiState.Content)
    ?.dayGroups
    ?.flatMap { it.entries }
    ?.filterIsInstance<HistoryEntry.Unscheduled>()
    ?.map { it.amount }
