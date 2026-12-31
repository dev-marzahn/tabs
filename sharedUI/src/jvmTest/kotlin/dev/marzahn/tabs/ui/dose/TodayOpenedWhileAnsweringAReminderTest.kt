package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.home.homeTestHarness
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class TodayOpenedWhileAnsweringAReminderTest {
  private val harness = homeTestHarness(TestScope(), instantOnReminderDay(LocalTime(8, 12)), TimeZone.UTC)
  private val screens = ScreensAroundAReminder(harness)
  private val eightOClock = reminderAt(LocalTime(8, 0))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    harness.viewModelStore.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun itOpensOnceTheAnswerIsSaved() = runComposeUiTest {
    openReminderAtEight(screens)
    val (storage) = holdUpSaves(1)
    onNodeWithText("Take all").performClick()
    askForTodayInVain()

    storage.complete(Unit)
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(1, harness.intakes.getAll().size)
  }

  @Test
  fun itWaitsForAnAnswerTappedDuringTheSaveToo() = runComposeUiTest {
    screens.addDaily("Demoxil", LocalTime(8, 0))
    openReminderAtEight(screens)
    val (first, second) = holdUpSaves(2)
    repeat(2) { onAllNodesWithText("Take")[it].performClick() }
    askForTodayInVain()

    first.complete(Unit)
    advanceToTheEnd()
    assertEquals(1, harness.intakes.getAll().size)
    assertEquals(eightOClock, screens.navigator.currentRoute)

    second.complete(Unit)
    advanceToTheEnd()
    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(2, harness.intakes.getAll().size)
  }

  @Test
  fun itStaysClosedAndTheScreenSaysSoWhenAnAnswerCouldNotBeSaved() = runComposeUiTest {
    screens.addDaily("Demoxil", LocalTime(8, 0))
    openReminderAtEight(screens)
    val (failing, second) = holdUpSaves(2)
    repeat(2) { onAllNodesWithText("Take")[it].performClick() }
    askForTodayInVain()

    failing.completeExceptionally(IllegalStateException("disk full"))
    second.complete(Unit)
    advanceToTheEnd()

    onNodeWithText("Couldn't save that change. Try again.").assertIsDisplayed()
    assertEquals(eightOClock, screens.navigator.currentRoute)
    assertEquals(1, harness.intakes.getAll().size)
  }

  @Test
  fun itOpensAtOnceWhenTheAnswerWasSavedBefore() = runComposeUiTest {
    openReminderAtEight(screens)
    onNodeWithText("Take all").performClick()
    advanceToTheEnd()
    assertEquals(eightOClock, screens.navigator.currentRoute)

    screens.navigator.showTopOfToday()

    assertEquals(Home, screens.navigator.currentRoute)
  }

  @Test
  fun itOpensAtOnceDuringASnoozeAndSaysItsFailure() = runComposeUiTest {
    openReminderAtEight(screens)
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    screens.navigator.showTopOfToday()
    assertEquals(Home, screens.navigator.currentRoute)
    failing.complete()
    advanceToTheEnd()

    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  private fun holdUpSaves(count: Int): List<CompletableDeferred<Unit>> {
    val holdUps = List(count) { CompletableDeferred<Unit>() }
    val next = holdUps.iterator()
    harness.scheduleDao.onBeforeTransaction = { next.next().await() }
    return holdUps
  }

  private fun ComposeUiTest.askForTodayInVain() {
    advanceToTheEnd()
    screens.navigator.showTopOfToday()
    advanceToTheEnd()
    assertEquals(eightOClock, screens.navigator.currentRoute)
  }
}
