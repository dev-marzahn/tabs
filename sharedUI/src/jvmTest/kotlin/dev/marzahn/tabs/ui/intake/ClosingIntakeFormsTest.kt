package dev.marzahn.tabs.ui.intake

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.EditIntake
import dev.marzahn.tabs.ui.navigation.History
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.LogIntake
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant

private const val SCREEN_FADE_MILLIS = 700

@OptIn(ExperimentalCoroutinesApi::class)
class ClosingIntakeFormsTest {
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun closingLogIntakeTwiceShowsToday() = assertClosingTwiceShows(listOf(Home)) { LogIntake() }

  @Test
  fun closingLogIntakeWithItsMedicationChosenTwiceShowsToday() =
    assertClosingTwiceShows(listOf(Home)) { LogIntake(addSamplex().id) }

  @Test
  fun closingEditIntakeTwiceShowsToday() = assertClosingTwiceShows(listOf(Home)) { EditIntake(logSamplex()) }

  @Test
  fun closingEditIntakeTwiceShowsHistory() =
    assertClosingTwiceShows(listOf(Home, History)) { EditIntake(logSamplex()) }

  @Test
  fun logIntakeSavedAsDosesOpenOverItKeepsThem() =
    assertSavingAsDosesOpenKeepsThem { LogIntake(addSamplex().id) }

  @Test
  fun editIntakeSavedAsDosesOpenOverItKeepsThem() =
    assertSavingAsDosesOpenKeepsThem { EditIntake(logSamplex()) }
}

private fun assertClosingTwiceShows(
  beneath: List<TabsRoute>,
  form: suspend IntakeFormsHarness.() -> TabsRoute,
) = runIntakeFormsTest { harness ->
  show(harness, beneath + harness.form())

  onNodeWithContentDescription("Close").performTouchInput { doubleClick() }
  waitForIdle()

  assertEquals<List<NavKey>>(beneath, harness.backStack.toList())
}

private fun assertSavingAsDosesOpenKeepsThem(
  form: suspend IntakeFormsHarness.() -> TabsRoute,
) = runIntakeFormsTest { harness ->
  show(harness, listOf(Home, harness.form()))
  onNode(hasSetTextAction()).performTextReplacement("2")
  harness.storage.lock()
  onNodeWithText("Save").performClick()

  mainClock.autoAdvance = false
  harness.navigator.navigate(DoseAnswer(LocalDateTime(2026, 12, 15, 13, 0)))
  mainClock.advanceTimeBy(SCREEN_FADE_MILLIS / 2L)
  harness.storage.unlock()
  mainClock.advanceTimeBy(SCREEN_FADE_MILLIS.toLong())

  onNodeWithText("Doses").assertIsDisplayed()
  assertEquals(listOf(Amount.parse("2")), harness.loggedAmounts())
}

@OptIn(ExperimentalTestApi::class)
private fun runIntakeFormsTest(test: suspend ComposeUiTest.(IntakeFormsHarness) -> Unit) = runComposeUiTest {
  val harness = IntakeFormsHarness()
  try {
    test(harness)
  } finally {
    harness.viewModels.viewModelStore.clear()
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.show(harness: IntakeFormsHarness, routes: List<TabsRoute>) {
  harness.backStack += routes
  setContent { harness.Screens() }
  waitForIdle()
}

@OptIn(KoinExperimentalAPI::class)
private class IntakeFormsHarness {
  private val clock = FakeClock(Instant.parse("2026-12-15T13:05:00Z"))
  private val timeZones = TimeZoneProvider { TimeZone.UTC }
  private val scheduleDao = InMemoryScheduleDao()
  private val medicationDao = InMemoryMedicationDao(scheduleDao)
  private val intakeDao = InMemoryIntakeDao()
  private val transactions = InMemoryTransactionRunner(medicationDao, scheduleDao)
  private val medications = MedicationRepository(
    medicationDao = medicationDao,
    stockDao = NoStockDao,
    scheduleVersioning = ScheduleVersioning(scheduleDao),
    intakeDao = intakeDao,
    transactionRunner = transactions,
    reminderScheduler = FakeReminderScheduler(),
    clock = clock,
  )
  val storage = Mutex()
  private val intakes = UnscheduledIntakeRepository(
    intakeDao = intakeDao,
    medicationDao = medicationDao,
    transactionRunner = LockableTransactionRunner(transactions, storage),
    clock = clock,
    timeZoneProvider = timeZones,
  )

  val backStack = mutableStateListOf<NavKey>()
  val navigator = TabsNavigator().apply { attach(backStack) }
  val viewModels = object : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
  }
  private val koin = koinApplication {
    modules(
      intakeUiModule,
      module {
        single { navigator }
        single { ScreenTitleFocus() }
        single { medications }
        single { intakes }
        single<Clock> { clock }
        single { timeZones }
        navigation<Home> { Text("Today") }
        navigation<History> { Text("History") }
        navigation<DoseAnswer> { Surface(Modifier.fillMaxSize()) { Text("Doses") } }
      },
    )
  }

  @Composable
  fun Screens() {
    CompositionLocalProvider(LocalViewModelStoreOwner provides viewModels) {
      KoinIsolatedContext(koin) {
        TabsTheme {
          NavDisplay(
            backStack = backStack,
            entryDecorators = listOf(
              rememberSaveableStateHolderNavEntryDecorator(),
              rememberViewModelStoreNavEntryDecorator(),
            ),
            transitionSpec = { fadeIn(tween(SCREEN_FADE_MILLIS)) togetherWith fadeOut(tween(SCREEN_FADE_MILLIS)) },
            entryProvider = koinEntryProvider(),
          )
        }
      }
    }
  }

  suspend fun addSamplex() =
    medications.add(Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true))

  suspend fun logSamplex(): Long {
    val entry = UnscheduledIntakeEntry(Amount.parse("1"), clock.now, clock.now, TimeZone.UTC)
    return intakes.record(addSamplex().id, entry).id
  }

  suspend fun loggedAmounts() = intakes.forDate(LocalDate(2026, 12, 15)).map { it.amount }
}

private class LockableTransactionRunner(
  private val transactions: TransactionRunner,
  private val storage: Mutex,
) : TransactionRunner {
  override suspend fun <T> runInTransaction(block: suspend () -> T): T =
    storage.withLock { transactions.runInTransaction(block) }
}
