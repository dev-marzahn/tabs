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

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class LeavingWhileAnswersAreSavedTest {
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
  fun theTopBarsBackKeepsAnAnswerWaitingForAnother() = runComposeUiTest {
    doses.openAtEight()
    assertBothAnswersAreKept(doses.eightOClock, WayToToday.TopBar)
  }

  @Test
  fun androidsBackKeepsAnAnswerWaitingForAnother() = runComposeUiTest {
    doses.openAtEight()
    assertBothAnswersAreKept(doses.eightOClock, WayToToday.Android)
  }

  @Test
  fun androidsBackOverAnotherReminderKeepsAnAnswerWaitingForAnother() = runComposeUiTest {
    doses.openOverAnotherReminder()
    assertBothAnswersAreKept(doses.tenPastEight, WayToToday.Android)
  }

  @Test
  fun goToTodayKeepsAChangeStillBeingSaved() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val changing = doses.showAllAnsweredWhileTheFirstIsChangedToSkipped()

    doses.leaveBy(WayToToday.GoToToday)
    assertEquals(doses.eightOClock, navigator.currentRoute)
    changing.complete(Unit)
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(1, doses.savedAnswers().count { it is Intake.Skipped })
  }

  @Test
  fun anAnswerTappedAfterBackIsWaitedForToo() = runComposeUiTest {
    doses.openAtEight()
    val (first, second) = doses.harness.holdUpSaves(2)
    onAllNodesWithText("Take")[0].performClick()
    advanceToTheEnd()
    doses.leaveBy(WayToToday.TopBar)
    onAllNodesWithText("Take")[1].performClick()

    first.complete(Unit)
    advanceToTheEnd()
    assertEquals(doses.eightOClock, navigator.currentRoute)
    second.complete(Unit)
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(2, doses.savedAnswers().size)
  }

  @Test
  fun aSnoozeStillRunningDoesNotHoldBackOnceTheAnswerIsSaved() = runComposeUiTest {
    doses.openAtEight()
    val (answer) = doses.harness.holdUpSaves(1)
    onAllNodesWithText("Take")[0].performClick()
    val snoozing = startSnooze(doses.harness.snooze.reminderSnooze)
    advanceToTheEnd()
    doses.leaveBy(WayToToday.TopBar)

    answer.complete(Unit)
    advanceToTheEnd()
    onNodeWithText("Today").assertIsDisplayed()
    snoozing.complete()
    advanceToTheEnd()

    onNodeWithText("Reminder snoozed. It comes back at 08:42.").assertIsDisplayed()
    assertEquals(1, doses.savedAnswers().size)
  }

  private suspend fun ComposeUiTest.assertBothAnswersAreKept(reminder: DoseAnswer, way: WayToToday) {
    val (first, second) = doses.takeBothHeldUp()
    doses.leaveBy(way)

    first.complete(Unit)
    advanceToTheEnd()
    assertEquals(reminder, navigator.currentRoute)
    second.complete(Unit)
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    assertEquals(2, doses.savedAnswers().size)
  }
}
