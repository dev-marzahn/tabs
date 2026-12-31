package dev.marzahn.tabs.ui.dose

import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.home.homeTestHarness
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.snooze.SnoozeNoticeEffect
import dev.marzahn.tabs.ui.test.FakeReminderSnooze
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock

private const val SNOOZE_FAILED_TITLE = "Couldn't snooze"

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class GoingToAndFromAnsweringAReminderTest {
  private val harness = homeTestHarness(TestScope(), at(LocalTime(8, 12)), TimeZone.UTC)
  private val screens = ScreensAroundAReminder(harness)
  private val eightOClock = DoseAnswer(dueAt(LocalTime(8, 0)))
  private val tenPastEight = DoseAnswer(dueAt(LocalTime(8, 10)))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    harness.viewModelStore.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun aSnoozeGoesToTodayWhichSaysWhenTheReminderComesBack() = runComposeUiTest {
    openReminder()

    onNodeWithText("Snooze").performClick()
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    onNodeWithText("Reminder snoozed. It comes back at 08:42.").assertIsDisplayed()
  }

  @Test
  fun aFailureWhileTheScreenIsStillLeavingIsSaidOnToday() = runComposeUiTest {
    openReminder()
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    onNodeWithContentDescription("Back").performClick()
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Snooze").assertExists()
    failing.complete()
    advanceToTheEnd()

    onNodeWithText("Snooze").assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailuresDialogWaitsForTodayWhileTheScreenIsStillLeaving() = runComposeUiTest {
    screens.addDaily("Demoxil", LocalTime(8, 0), LocalTime(8, 10))
    openReminder()
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    onNodeWithContentDescription("Back").performClick()
    advance(MID_CHANGE_MILLIS)
    failing.complete()
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Snooze").assertExists()
    onNodeWithText(SNOOZE_FAILED_TITLE).assertDoesNotExist()

    advanceToTheEnd()
    onNodeWithText("Snooze").assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED_TITLE).assertIsDisplayed()
  }

  @Test
  fun aFailureUnderAnotherRemindersScreenIsSaidOnTodayAndNotThere() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    openReminder()
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    screens.navigator.navigate(tenPastEight)
    advanceToTheEnd()
    failing.complete()
    advanceToTheEnd()
    onNodeWithText("Due at 08:10").assertIsDisplayed()
    onNodeWithText(SNOOZE_FAILED).assertDoesNotExist()

    onNodeWithContentDescription("Back").performClick()
    advanceToTheEnd()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aSnoozeThatEndsUnderAnotherRemindersScreenLeavesItInFront() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    openReminder()
    val snoozing = startSnooze(harness.snooze.reminderSnooze)

    screens.navigator.navigate(tenPastEight)
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Due at 08:00").assertExists()
    snoozing.complete()
    advanceToTheEnd()

    onNodeWithText("Due at 08:10").assertIsDisplayed()
  }

  @Test
  fun todayAskedForDuringASaveOpensOnceTheAnswerIsSaved() = runComposeUiTest {
    openReminder()
    val storage = holdUpStorage()
    onNodeWithText("Take all").performClick()
    askForTodayInVain()

    storage.complete()
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(1, harness.intakes.getAll().size)
  }

  @Test
  fun todayAskedForDuringASaveWaitsForTheAnswerTappedMeanwhileToo() = runComposeUiTest {
    screens.addDaily("Demoxil", LocalTime(8, 0))
    openReminder()
    val storages = ArrayDeque(listOf(Job(), Job()))
    val (first, second) = storages.toList()
    harness.scheduleDao.onBeforeTransaction = { storages.removeFirst().join() }
    repeat(2) { onAllNodesWithText("Take")[it].performClick() }
    askForTodayInVain()

    first.complete()
    advanceToTheEnd()
    assertEquals(1, harness.intakes.getAll().size)
    assertEquals(eightOClock, screens.navigator.currentRoute)

    second.complete()
    advanceToTheEnd()
    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(2, harness.intakes.getAll().size)
  }

  @Test
  fun anAnswerThatCouldNotBeSavedIsSaidInPlaceOfOpeningToday() = runComposeUiTest {
    openReminder()
    val storage = holdUpStorage()
    harness.intakeDao.writeFailure = IllegalStateException("disk full")
    onNodeWithText("Take all").performClick()
    askForTodayInVain()

    storage.complete()
    advanceToTheEnd()

    onNodeWithText("Couldn't save that change. Try again.").assertIsDisplayed()
    onNodeWithText("Take all").assertIsDisplayed()
  }

  @Test
  fun todayOpensAtOnceWhenTheAnswerWasSavedBefore() = runComposeUiTest {
    openReminder()
    onNodeWithText("Take all").performClick()
    advanceToTheEnd()
    assertEquals(eightOClock, screens.navigator.currentRoute)

    screens.navigator.showTopOfToday()

    assertEquals(Home, screens.navigator.currentRoute)
  }

  @Test
  fun todayAskedForDuringASnoozeOpensAtOnceAndSaysItsFailure() = runComposeUiTest {
    openReminder()
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    screens.navigator.showTopOfToday()
    assertEquals(Home, screens.navigator.currentRoute)
    failing.complete()
    advanceToTheEnd()

    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun snoozeIsCheckedAgainEachTimeTheAppComesToTheFront() = runComposeUiTest {
    openReminder(missedAt = LocalTime(9, 0))
    onNodeWithText("Snooze").assertExists()

    screens.phone.moveTo(Lifecycle.State.STARTED)
    harness.clock.now = at(LocalTime(8, 31))
    screens.phone.moveTo(Lifecycle.State.RESUMED)
    advanceToTheEnd()

    onNodeWithText("Take all").assertExists()
    onNodeWithText("Snooze").assertDoesNotExist()
  }

  @Test
  fun theDosesAreThereWhileTheScreenIsStillOpening() = runComposeUiTest {
    screens.addDaily("Examplin", LocalTime(8, 0))
    showToday()

    screens.navigator.navigate(eightOClock)
    advance(MID_CHANGE_MILLIS)

    onNodeWithText("Today").assertExists()
    onNodeWithText("Examplin 10 mg").assertExists()
  }

  private suspend fun ComposeUiTest.openReminder(missedAt: LocalTime = LocalTime(20, 0)) {
    screens.addDaily("Examplin", LocalTime(8, 0), missedAt)
    showToday()
    screens.navigator.navigate(eightOClock)
    advanceToTheEnd()
  }

  private fun holdUpStorage(): CompletableJob =
    Job().also { storage -> harness.scheduleDao.onBeforeTransaction = { storage.join() } }

  private fun ComposeUiTest.askForTodayInVain() {
    advanceToTheEnd()
    screens.navigator.showTopOfToday()
    advanceToTheEnd()
    assertEquals(eightOClock, screens.navigator.currentRoute)
  }

  private fun ComposeUiTest.showToday() {
    mainClock.autoAdvance = false
    setContent { screens.Content() }
    advanceToTheEnd()
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.startFailingSnooze(reminderSnooze: FakeReminderSnooze): CompletableJob {
  reminderSnooze.failure = IllegalStateException("no alarm")
  return startSnooze(reminderSnooze)
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.startSnooze(reminderSnooze: FakeReminderSnooze): CompletableJob {
  val holdUp = Job()
  reminderSnooze.heldUpBy = holdUp
  onNodeWithText("Snooze").performClick()
  return holdUp
}

private fun dueAt(time: LocalTime) = LocalDateTime(2026, 12, 15, time.hour, time.minute)

private fun at(time: LocalTime) = dueAt(time).toInstant(TimeZone.UTC)

@OptIn(KoinExperimentalAPI::class)
private class ScreensAroundAReminder(private val harness: HomeTestHarness) {
  private val backStack = mutableStateListOf<NavKey>(Home)
  val navigator = TabsNavigator().apply { attach(backStack) }
  val phone = Phone()
  private val viewModels = object : ViewModelStoreOwner {
    override val viewModelStore = harness.viewModelStore
  }
  private val koin = koinApplication {
    modules(
      doseAnswerUiModule,
      module {
        single { navigator }
        single { ScreenTitleFocus() }
        single { harness.doses }
        single { harness.intakes }
        single<Clock> { harness.clock }
        single<TimeZoneProvider> { harness.timeZoneProvider }
        single { harness.snooze.notices }
        factory { harness.snooze.doseAnswerSnooze() }
        navigation<Home> { Today() }
      },
    )
  }

  suspend fun addDaily(name: String, vararg times: LocalTime) {
    harness.addDailyMed(name, times.map { ScheduleTime(it, Amount.parse("1")) })
  }

  @Composable
  fun Content() = CompositionLocalProvider(
    LocalLifecycleOwner provides phone,
    LocalViewModelStoreOwner provides viewModels,
  ) {
    KoinIsolatedContext(koin) {
      TabsTheme {
        val entries = rememberDecoratedNavEntries(
          backStack = backStack,
          entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
          ),
          entryProvider = koinEntryProvider(),
        )
        ScreensOf(navigator, entries)
      }
    }
  }

  @Composable
  private fun Today() {
    val snackbars = remember { SnackbarLayers() }
    val unread by harness.snooze.notices.unread.collectAsStateWithLifecycle()
    Scaffold(snackbarHost = { TabsSnackbarHost(snackbars) }) { Text("Today") }
    SnoozeNoticeEffect(
      unread = unread,
      is24Hour = true,
      snackbars = snackbars,
      returnFocus = {},
      onAcknowledge = harness.snooze.notices::acknowledge,
    )
  }
}

private class Phone : LifecycleOwner {
  override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }

  fun moveTo(state: Lifecycle.State) {
    lifecycle.currentState = state
  }
}
