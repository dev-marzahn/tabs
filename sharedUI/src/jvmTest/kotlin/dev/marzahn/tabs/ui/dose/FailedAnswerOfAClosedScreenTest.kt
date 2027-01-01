package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.home.WholeToday
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SAVE_FAILED = "Couldn't save that change. Try again."

@OptIn(ExperimentalTestApi::class)
context(ui: ComposeUiTest)
private fun CompletableDeferred<Unit>.fail() {
  completeExceptionally(IllegalStateException("disk full"))
  ui.advanceToTheEnd()
}

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class FailedAnswerOfAClosedScreenTest {
  private lateinit var today: WholeToday
  private val doses = TwoDosesToAnswer { harness -> WholeToday(harness).also { today = it }.module }
  private val navigator = doses.screens.navigator

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    today.close()
    Dispatchers.resetMain()
  }

  @Test
  fun todaySaysOnceThatASaveFailedAfterBackFromAnotherReminder() = runWithTabs {
    val saving = takeAtEightAndOpenTenPastEight()
    doses.leaveBy(WayToToday.TopBar)
    assertEquals(Home, navigator.currentRoute)

    saving.fail()

    assertSaidOnceOnToday()
  }

  @Test
  fun todaySaysOnceThatASaveFailedBehindAnotherReminder() = runWithTabs {
    val saving = takeAtEightAndOpenTenPastEight()

    saving.fail()
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    doses.leaveBy(WayToToday.TopBar)

    assertSaidOnceOnToday()
  }

  @Test
  fun todaySaysOnceThatASaveFailedWhenBackCameBeforeTheScreenWasDrawnAgain() = runWithTabs {
    doses.openAtEight()
    val (saving) = doses.harness.holdUpSaves(1)
    onAllNodesWithText("Take")[0].performClick()
    doses.screens.backSwipe.finish()
    assertEquals(Home, navigator.currentRoute)
    advanceToTheEnd()

    saving.fail()

    assertSaidOnceOnToday()
  }

  @Test
  fun aFailureSeenOnItsOwnScreenIsNotSaidOnToday() = runWithTabs {
    doses.openAtEight()
    val (saving) = doses.harness.holdUpSaves(1)
    onAllNodesWithText("Take")[0].performClick()
    saving.fail()
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()

    doses.leaveBy(WayToToday.TopBar)

    assertEquals(Home, navigator.currentRoute)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  }

  @Test
  fun anAnswerSavedAfterItsScreenHasClosedSaysNothing() = runWithTabs {
    val saving = takeAtEightAndOpenTenPastEight()
    doses.leaveBy(WayToToday.TopBar)

    saving.complete(Unit)
    advanceToTheEnd()

    assertEquals(1, doses.savedAnswers().size)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  }

  @Test
  fun theSameRemindersScreenOpenedAgainSaysItInPlaceOfToday() = runWithTabs {
    val saving = takeAtEightAndOpenTenPastEight()
    saving.fail()

    navigator.navigate(doses.eightOClock)
    advanceToTheEnd()
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    advance(LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS)
    doses.leaveBy(WayToToday.TopBar)

    assertEquals(Home, navigator.currentRoute)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  }

  private fun runWithTabs(test: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
    try {
      test()
    } finally {
      doses.harness.viewModelStore.clear()
    }
  }

  private suspend fun ComposeUiTest.takeAtEightAndOpenTenPastEight(): CompletableDeferred<Unit> {
    doses.screens.addDaily("Placebrin", LocalTime(8, 10))
    doses.openAtEight()
    val (saving) = doses.harness.holdUpSaves(1)
    onAllNodesWithText("Take")[0].performClick()
    advanceToTheEnd()
    navigator.navigate(doses.tenPastEight)
    advanceToTheEnd()
    return saving
  }

  private fun ComposeUiTest.assertSaidOnceOnToday() {
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    advance(LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()

    navigator.navigate(doses.tenPastEight)
    advanceToTheEnd()
    doses.leaveBy(WayToToday.TopBar)
    assertEquals(Home, navigator.currentRoute)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  }
}
