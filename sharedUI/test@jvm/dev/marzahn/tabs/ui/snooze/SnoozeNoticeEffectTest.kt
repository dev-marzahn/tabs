package dev.marzahn.tabs.ui.snooze

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.test.LONGER_THAN_ANY_PASSING_SNACKBAR_MS
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SnoozeNoticeEffectTest {
  private val tooLate = SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed = listOf("Examplin 10 mg"))
  private val today = TodayWithSnoozeNotices()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSnoozeIsSaidOnceAndGoesByItself() = runComposeUiTest {
    mainClock.autoAdvance = false
    today.post(snoozed)
    today.showIn(this)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZED).assertIsDisplayed()
    assertEquals(1, today.focusReturns)

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)

    onNodeWithText(SNOOZED).assertDoesNotExist()
    assertEquals(0, today.unreadCount)
  }

  @Test
  fun aFailureStaysUntilItIsClosed() = runComposeUiTest {
    today.post(failed)
    today.showIn(this)
    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(FAILED).assertIsDisplayed()
    assertEquals(1, today.unreadCount)

    onNode(hasClickAction()).performClick()
    waitForIdle()

    onNodeWithText(FAILED).assertDoesNotExist()
    assertEquals(0, today.unreadCount)
  }

  @Test
  fun aFailureLeavesWhenSnoozeIsTappedAgain() = runComposeUiTest {
    today.post(failed)
    today.showIn(this)
    onNodeWithText(FAILED).assertIsDisplayed()

    today.forget(eightOClock)
    waitForIdle()

    onNodeWithText(FAILED).assertDoesNotExist()
  }

  @Test
  fun aSecondEqualResultIsSaidAgain() = runComposeUiTest {
    today.post(tooLate)
    today.showIn(this)
    onNodeWithText("OK").performClick()
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()

    today.post(tooLate)
    waitForIdle()

    onNodeWithText("Too late to snooze").assertIsDisplayed()
  }

  @Test
  fun theDialogComesBackWithTheScreenUntilOkIsTapped() = runComposeUiTest {
    today.post(tooLate)
    today.showIn(this)
    onNodeWithText("Too late to snooze").assertIsDisplayed()
    today.isShown = false
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()

    today.isShown = true
    waitForIdle()
    onNodeWithText("Too late to snooze").assertIsDisplayed()
    assertEquals(0, today.focusReturns)

    onNodeWithText("OK").performClick()
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()
    assertEquals(0, today.unreadCount)
    assertEquals(1, today.focusReturns)
  }

  @Test
  fun aResultWaitsForTodayToBeShown() = runComposeUiTest {
    today.isShown = false
    today.showIn(this)
    today.post(snoozed)
    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    assertEquals(1, today.unreadCount)

    mainClock.autoAdvance = false
    today.isShown = true
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)

    onNodeWithText(SNOOZED).assertIsDisplayed()
  }
}
