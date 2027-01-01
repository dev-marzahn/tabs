package dev.marzahn.tabs.ui.snooze

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SNOOZED_LATER = "Reminder snoozed. It comes back at 08:43."
private const val FAILED_TITLE = "Couldn't snooze"

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SeveralSnoozeNoticesTest {
  private val tenPastEight = LocalDateTime(2026, 12, 15, 8, 10)
  private val snoozedLater = snoozed.copy(backAt = LocalTime(8, 43))
  private val failedWithAMissedDose = SnoozeResult.Failed(alreadyMissed = listOf("Demoxil 10 mg"))
  private val today = TodayWithSnoozeNotices()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun twoResultsAreSaidOneAfterTheOtherAndFocusReturnsOnce() = runComposeUiTest {
    today.post(snoozed)
    today.post(snoozedLater, dueAt = tenPastEight)
    showToday()
    onNodeWithText(SNOOZED).assertIsDisplayed()

    waitUntilTheFirstIsRead()

    onNodeWithText(SNOOZED_LATER).assertIsDisplayed()
    assertEquals(1, today.focusReturns)
  }

  @Test
  fun focusReturnsWhenAnotherResultArrivesAndNotOnceItIsSaid() = runComposeUiTest {
    today.post(snoozed)
    showToday()

    today.post(snoozedLater, dueAt = tenPastEight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZED).assertIsDisplayed()
    assertEquals(2, today.focusReturns)

    waitUntilTheFirstIsRead()
    onNodeWithText(SNOOZED_LATER).assertIsDisplayed()
    assertEquals(2, today.focusReturns)
  }

  @Test
  fun aFailureThatComesBackLeavesFocusAlone() = runComposeUiTest {
    today.post(failed)
    showToday()
    today.post(snoozed, dueAt = tenPastEight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZED).assertIsDisplayed()
    assertEquals(2, today.focusReturns)

    waitUntilTheFirstIsRead()

    onNodeWithText(FAILED).assertIsDisplayed()
    assertEquals(2, today.focusReturns)
  }

  @Test
  fun aFailuresDialogShowsAtOnceOverAnotherFailuresSnackbarWhichThenComesBack() = runComposeUiTest {
    today.post(failed)
    showToday()
    onNodeWithText(FAILED).assertIsDisplayed()

    today.post(failedWithAMissedDose, dueAt = tenPastEight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(FAILED_TITLE).assertIsDisplayed()
    onNodeWithText(FAILED).assertDoesNotExist()
    assertEquals(1, today.focusReturns)

    onNodeWithText("OK").performClick()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(FAILED_TITLE).assertDoesNotExist()
    onNodeWithText(FAILED).assertIsDisplayed()
    assertEquals(2, today.focusReturns)
  }

  private fun ComposeUiTest.showToday() {
    mainClock.autoAdvance = false
    today.showIn(this)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  }

  private fun ComposeUiTest.waitUntilTheFirstIsRead() {
    mainClock.advanceTimeUntil(LONGER_THAN_ANY_PASSING_SNACKBAR_MS) { today.unreadCount == 1 }
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  }
}
