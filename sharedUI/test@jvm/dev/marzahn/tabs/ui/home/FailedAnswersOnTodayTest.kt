package dev.marzahn.tabs.ui.home

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import dev.marzahn.tabs.ui.test.LONGER_THAN_ANY_PASSING_SNACKBAR_MS
import dev.marzahn.tabs.ui.test.LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
import kotlinx.datetime.LocalTime
import kotlin.test.Test

private const val SAVE_FAILED = "Couldn't save that change. Try again."
private const val TOO_SHORT_TO_BE_SEEN_MS = 300L

@OptIn(ExperimentalTestApi::class)
class FailedAnswersOnTodayTest {
  private val tenPastEight = LocalTime(8, 10)

  @Test
  fun aFailedAnswerWaitsUntilTheDoseSheetIsClosed() = todayWithSnackbarsTest { today ->
    today.openSheetOfDoseAt(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    today.failToSaveOnAClosedScreen(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()

    today.doseSheet.dismiss()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)

    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailedAnswerWaitsUntilADialogAboutASnoozeIsClosed() = todayWithSnackbarsTest { today ->
    today.post(SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed = listOf("Examplin 10 mg")))
    today.failToSaveOnAClosedScreen(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText("Too late to snooze").assertIsDisplayed()
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()

    onNodeWithText("OK").performClick()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)

    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailedAnswerCoveredBeforeItCouldBeSeenIsSaidAgain() = todayWithSnackbarsTest { today ->
    today.failToSaveOnAClosedScreen(eight)
    awaitSaveFailed()
    mainClock.advanceTimeBy(TOO_SHORT_TO_BE_SEEN_MS)
    coverWithTheSheetFor(TIME_TO_APPEAR_MS, today)

    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailedAnswerCoveredAfterItCouldBeSeenIsNotSaidAgain() = todayWithSnackbarsTest { today ->
    today.failToSaveOnAClosedScreen(eight)
    awaitSaveFailed()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    coverWithTheSheetFor(TIME_TO_APPEAR_MS, today)

    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  }

  @Test
  fun failedAnswersWaitingBehindAnotherMessageAreSaidByOneSnackbar() =
    todayWithSnackbarsTest(dosesAt = listOf(eight, tenPastEight)) { today ->
      today.snooze(eight)
      mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
      today.failToSaveOnAClosedScreen(eight)
      mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
      today.failToSaveOnAClosedScreen(tenPastEight)
      awaitSaveFailed()

      mainClock.advanceTimeBy(LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS)
      onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    }

  @Test
  fun anAnswerThatFailsWhileAnotherFailureShowsIsSaidAfterIt() =
    todayWithSnackbarsTest(dosesAt = listOf(eight, tenPastEight)) { today ->
      today.failToSaveOnAClosedScreen(eight)
      awaitSaveFailed()
      mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
      today.failToSaveOnAClosedScreen(tenPastEight)

      mainClock.advanceTimeBy(LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS - TIME_TO_APPEAR_MS)
      onNodeWithText(SAVE_FAILED).assertIsDisplayed()
      mainClock.advanceTimeBy(LONGER_THAN_ONE_SNACKBAR_BUT_NOT_TWO_MS)
      onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    }

  private fun ComposeUiTest.coverWithTheSheetFor(millis: Long, today: TodayWithSnackbars) {
    today.openSheetOfDoseAt(eight)
    mainClock.advanceTimeBy(millis)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    today.doseSheet.dismiss()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  }

  private fun ComposeUiTest.awaitSaveFailed() = mainClock.advanceTimeUntil(LONGER_THAN_ANY_PASSING_SNACKBAR_MS) {
    onAllNodesWithText(SAVE_FAILED).fetchSemanticsNodes().isNotEmpty()
  }
}
