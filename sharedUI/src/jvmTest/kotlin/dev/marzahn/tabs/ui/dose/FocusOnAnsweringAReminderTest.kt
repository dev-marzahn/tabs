package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.dose.DoseAnswerScreenFixture.Companion.oneDoseToAnswer
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class FocusOnAnsweringAReminderTest {
  private val fixture = DoseAnswerScreenFixture(oneDoseToAnswer(isSnoozeOffered = true))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFailuresSnackbarIsAboveTheBottomBarAndFocusStaysOnSnooze() = runComposeUiTest {
    with(fixture) {
      showScreen()
      failWith(SnoozeResult.Failed(alreadyMissed = emptyList()))
    }

    val snackbar = onNodeWithText(SNOOZE_FAILED).assertIsDisplayed().getUnclippedBoundsInRoot()
    val count = onNodeWithText("1 dose left to answer").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(snackbar.bottom <= count.top)
    onNodeWithText("Snooze").assertIsFocused()
  }

  @Test
  fun afterAFailuresDialogClosesFocusGoesToSnooze() = runComposeUiTest {
    with(fixture) {
      showScreen()
      failWith(SnoozeResult.Failed(alreadyMissed = listOf("Demoxil 10 mg")))
    }
    onNodeWithText("Couldn't snooze").assertIsDisplayed()

    onNodeWithText("OK").performClick()
    waitForIdle()

    onNodeWithText("Couldn't snooze").assertDoesNotExist()
    onNodeWithText("Snooze").assertIsFocused()
  }

  @Test
  fun ifSnoozeWentWhileAFailuresDialogWasOpenFocusGoesToTakeAll() =
    assertFocusAfterAFailuresDialog(oneDoseToAnswer(isSnoozeOffered = false), focused = "Take all")

  @Test
  fun ifNoDoseIsLeftWhenAFailuresDialogClosesFocusGoesToAllAnswered() =
    assertFocusAfterAFailuresDialog(DoseAnswerContentState.AllAnswered, focused = "All answered")

  private fun assertFocusAfterAFailuresDialog(contentMeanwhile: DoseAnswerContentState, focused: String) =
    runComposeUiTest {
      val opening = DoseAnswerScreenFixture(DoseAnswerContentState.Loading)
      with(opening) {
        showScreen()
        failWith(SnoozeResult.Failed(alreadyMissed = listOf("Demoxil 10 mg")))
        showContent(contentMeanwhile)
      }

      onNodeWithText("OK").performClick()
      waitForIdle()

      onNodeWithText(focused).assertIsFocused()
    }

  @Test
  fun whenSnoozeGoesFromUnderTheScreenReaderTakeAllTakesFocus() = runComposeUiTest {
    with(fixture) {
      showScreen()
      showContent(oneDoseToAnswer(isSnoozeOffered = false))
    }

    onNodeWithText("Take all").assertIsFocused()
    assertEquals(1, fixture.readerMoves)
  }

  @Test
  fun whenNoDoseIsLeftToAnswerAllAnsweredTakesFocus() = runComposeUiTest {
    with(fixture) {
      showScreen()
      showContent(DoseAnswerContentState.AllAnswered)
    }

    onNodeWithText("All answered").assertIsFocused()
    assertEquals(1, fixture.readerMoves)
  }

  @Test
  fun openingWithoutSnoozeMovesNoFocus() = runComposeUiTest {
    val opening = DoseAnswerScreenFixture(DoseAnswerContentState.Loading)
    with(opening) {
      showScreen()
      showContent(oneDoseToAnswer(isSnoozeOffered = false))
    }

    onNodeWithText("Take all").assertIsNotFocused()
    assertEquals(0, opening.readerMoves)
  }
}
