package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

private const val SAVE_FAILED = "Couldn't save that change. Try again."

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class FailedAnswerWhileLeavingTest {
  private val doses = TwoDosesToAnswer()
  private val navigator = doses.screens.navigator

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    doses.harness.viewModelStore.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun itIsSaidAfterTheTopBarsBack() = runComposeUiTest {
    doses.openAtEight()
    assertItIsSaidAndANewBackLeaves(doses.eightOClock, WayToToday.TopBar)
  }

  @Test
  fun itIsSaidAfterAndroidsBack() = runComposeUiTest {
    doses.openAtEight()
    assertItIsSaidAndANewBackLeaves(doses.eightOClock, WayToToday.Android)
  }

  @Test
  fun itIsSaidAfterAndroidsBackOverAnotherReminder() = runComposeUiTest {
    doses.openOverAnotherReminder()
    assertItIsSaidAndANewBackLeaves(doses.tenPastEight, WayToToday.Android)
  }

  @Test
  fun itIsSaidOverAllAnsweredAfterGoToToday() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val changing = doses.showAllAnsweredWhileTheFirstIsChangedToSkipped()

    doses.leaveBy(WayToToday.GoToToday)
    changing.completeExceptionally(IllegalStateException("disk full"))
    advanceToTheEnd()

    onNodeWithText("All answered").assertIsDisplayed()
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    assertEquals(doses.eightOClock, navigator.currentRoute)
  }

  @Test
  fun aFailureBeforeBackKeepsTheScreenOnceTheOthersAreSaved() = runComposeUiTest {
    doses.openAtEight()
    val (failing, second) = doses.takeBothHeldUp()
    failing.completeExceptionally(IllegalStateException("disk full"))
    advanceToTheEnd()

    doses.leaveBy(WayToToday.TopBar)
    second.complete(Unit)
    advanceToTheEnd()

    assertEquals(doses.eightOClock, navigator.currentRoute)
    assertEquals(1, doses.savedAnswers().size)
  }

  @Test
  fun aFailedTakeIsSaidAfterBackAlsoWhenASkipOfTheSameDoseIsSaved() = runComposeUiTest {
    doses.openAtEight()
    val (taking, skipping) = doses.harness.holdUpSaves(2)
    onAllNodesWithText("Take")[0].performClick()
    onAllNodesWithText("Skip")[0].performClick()
    doses.leaveBy(WayToToday.TopBar)

    doses.harness.clock.now += 1.seconds
    taking.completeExceptionally(IllegalStateException("disk full"))
    skipping.complete(Unit)
    advanceToTheEnd()

    assertIs<Intake.Skipped>(doses.savedAnswers().single())
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    assertEquals(doses.eightOClock, navigator.currentRoute)
    doses.leaveBy(WayToToday.TopBar)
    assertEquals(Home, navigator.currentRoute)
  }

  private suspend fun ComposeUiTest.assertItIsSaidAndANewBackLeaves(reminder: DoseAnswer, way: WayToToday) {
    val (first, failing) = doses.takeBothHeldUp()
    doses.leaveBy(way)

    first.complete(Unit)
    failing.completeExceptionally(IllegalStateException("disk full"))
    advanceToTheEnd()
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    assertEquals(reminder, navigator.currentRoute)
    assertEquals(1, doses.savedAnswers().size)

    doses.leaveBy(way)
    assertEquals(Home, navigator.currentRoute)
  }
}
