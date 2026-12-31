package dev.marzahn.tabs.ui.snooze

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SNOOZED = "Reminder snoozed. It comes back at 08:42."
private const val FAILED = "Tabs couldn't snooze this reminder, so it may not come back. Try again."
private const val TIME_TO_APPEAR_MS = 1_000L
private const val LONGER_THAN_ANY_PASSING_SNACKBAR_MS = 30_000L

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SnoozeNoticeEffectTest {
  private val snoozed = SnoozeResult.Snoozed(LocalTime(8, 42), 1, emptyList(), emptyList())
  private val failed = SnoozeResult.Failed(alreadyMissed = emptyList())
  private val tooLate = SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed = listOf("Examplin 10 mg"))
  private val notices = SnoozeNotices()
  private var isTodayShown by mutableStateOf(true)
  private var focusReturns = 0

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSnoozeIsSaidOnceAndGoesByItself() = runComposeUiTest {
    mainClock.autoAdvance = false
    post(snoozed)
    showToday()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZED).assertIsDisplayed()
    assertEquals(1, focusReturns)

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)

    onNodeWithText(SNOOZED).assertDoesNotExist()
    assertNull(notices.unread.value)
  }

  @Test
  fun aFailureStaysUntilItIsClosed() = runComposeUiTest {
    post(failed)
    showToday()
    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(FAILED).assertIsDisplayed()
    assertNotNull(notices.unread.value)

    onNode(hasClickAction()).performClick()
    waitForIdle()

    onNodeWithText(FAILED).assertDoesNotExist()
    assertNull(notices.unread.value)
  }

  @Test
  fun aFailureLeavesWhenSnoozeIsTappedAgain() = runComposeUiTest {
    post(failed)
    showToday()
    onNodeWithText(FAILED).assertIsDisplayed()

    notices.clear()
    waitForIdle()

    onNodeWithText(FAILED).assertDoesNotExist()
  }

  @Test
  fun aSecondEqualResultIsSaidAgain() = runComposeUiTest {
    post(tooLate)
    showToday()
    onNodeWithText("OK").performClick()
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()

    post(tooLate)
    waitForIdle()

    onNodeWithText("Too late to snooze").assertIsDisplayed()
  }

  @Test
  fun theDialogComesBackWithTheScreenUntilOkIsTapped() = runComposeUiTest {
    post(tooLate)
    showToday()
    onNodeWithText("Too late to snooze").assertIsDisplayed()
    isTodayShown = false
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()

    isTodayShown = true
    waitForIdle()
    onNodeWithText("Too late to snooze").assertIsDisplayed()
    assertEquals(0, focusReturns)

    onNodeWithText("OK").performClick()
    waitForIdle()
    onNodeWithText("Too late to snooze").assertDoesNotExist()
    assertNull(notices.unread.value)
    assertEquals(1, focusReturns)
  }

  @Test
  fun aResultWaitsForTodayToBeShown() = runComposeUiTest {
    isTodayShown = false
    showToday()
    post(snoozed)
    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    assertNotNull(notices.unread.value)

    mainClock.autoAdvance = false
    isTodayShown = true
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)

    onNodeWithText(SNOOZED).assertIsDisplayed()
  }

  private fun post(result: SnoozeResult) = notices.post(LocalDateTime(2026, 12, 15, 8, 0), result)

  private fun ComposeUiTest.showToday() = setContent {
    TabsTheme {
      if (isTodayShown) {
        val snackbarHostState = remember { SnackbarHostState() }
        val notice by notices.unread.collectAsState()
        SnackbarHost(snackbarHostState)
        SnoozeNoticeEffect(
          notice = notice,
          is24Hour = true,
          snackbarHostState = snackbarHostState,
          returnFocus = { focusReturns++ },
          onAcknowledge = notices::acknowledge,
        )
      }
    }
  }
}
