package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.dose.DoseAnswerScreenFixture.Companion.dosesToAnswer
import dev.marzahn.tabs.ui.dose.DoseAnswerScreenFixture.Companion.oneDoseToAnswer
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val WHOLE_STEP_MILLIS = 3_000L
private const val QUICK_TAP_MILLIS = 100L
private const val FRAME_MILLIS = 16L
private const val SCROLL_PIXELS = 100f
private const val DRIFT_PIXELS = 40f

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class LastAnswerTest {
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun theRowShowsItsAnswerBeforeAllAnsweredComesIn() = runComposeUiTest {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = true))

    tap("Take")
    advance(MID_CHANGE_MILLIS)

    onNodeWithText("Taken 08:12").assertExists()
    onNodeWithText("1 dose left to answer").assertIsDisplayed()
    onNodeWithText("Snooze").assertIsDisplayed()
    onNodeWithText("All answered").assertDoesNotExist()
    onNode(hasText("Due at 08:00") and isFocused()).assertExists()
    assertEquals(1, fixture.readerMoves)

    advance(WHOLE_STEP_MILLIS)
    onNodeWithText("Examplin 10 mg").assertDoesNotExist()
    onNodeWithText("Go to Today").assertIsDisplayed()
    onNodeWithText("All answered").assertIsFocused()
    assertEquals(2, fixture.readerMoves)
  }

  @Test
  fun withTheAnimationsOffAllAnsweredIsThereAtOnce() = runWithoutAnimations {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = true))

    tap("Take")
    advance(SWITCH_MILLIS)

    onNodeWithText("Examplin 10 mg").assertDoesNotExist()
    onNodeWithText("Snooze").assertDoesNotExist()
    onNodeWithText("All answered").assertIsFocused()
    assertEquals(1, fixture.readerMoves)
  }

  @Test
  fun withTheAnimationsOffNoFrameShowsTheDosesUnderAllAnswered() = runWithoutAnimations {
    show(oneDoseToAnswer(isSnoozeOffered = true))
    tap("Take")

    repeat(10) {
      assertEquals(1, countOf("Examplin 10 mg") + countOf("All answered"))
      assertEquals(1, countOf("Snooze") + countOf("Go to Today"))
      advance(FRAME_MILLIS)
    }
    onNodeWithText("All answered").assertIsDisplayed()
  }

  @Test
  fun untilTheStepIsOverOnlyBackTakesATap() = runComposeUiTest {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = true))
    val snooze = centerOf("Snooze")
    val row = centerOf("Examplin 10 mg")
    tap("Take all")

    repeat(5) {
      advance(MID_CHANGE_MILLIS)
      tap(snooze)
      tap(row)
    }
    assertEquals(listOf("Take all"), fixture.taps)

    tap(onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.center)
    assertEquals(listOf("Take all", "Today"), fixture.taps)
  }

  @Test
  fun aQuickSecondTapDoesNotAnswerTheRowThatMovedUnderTheFinger() = runWithoutAnimations {
    val fixture = show(dosesToAnswer("Examplin 10 mg", "Demoxil 250 mg", "Placebrin 1 mg"), fontScale = 2f)
    val skip = onAllNodesWithText("Skip")[0].fetchSemanticsNode().boundsInRoot.center

    tap(skip)
    tap(skip, millisSinceLastTap = QUICK_TAP_MILLIS)
    assertEquals(listOf("Skip"), fixture.taps)
  }

  @Test
  fun aQuickSecondTapOnTakeAllDoesNotGoToToday() = runWithoutAnimations {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = false))
    val takeAll = centerOf("Take all")

    repeat(2) { tap(takeAll, millisSinceLastTap = QUICK_TAP_MILLIS) }

    assertEquals(listOf("Take all"), fixture.taps)
  }

  @Test
  fun aQuickSecondTapAfterAPressThatDriftedDoesNotGoToToday() = runWithoutAnimations {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = false))
    val takeAll = centerOf("Take all")

    onRoot().performTouchInput { swipe(start = takeAll - Offset(DRIFT_PIXELS, 0f), end = takeAll) }
    tap(takeAll, millisSinceLastTap = QUICK_TAP_MILLIS)

    assertEquals(listOf("Take all"), fixture.taps)
  }

  @Test
  fun aTapRightAfterAScrollThatEndedThereIsTaken() = runWithoutAnimations {
    val fixture = show(oneDoseToAnswer(isSnoozeOffered = false))
    val take = centerOf("Take")

    onRoot().performTouchInput { swipe(start = take - Offset(0f, SCROLL_PIXELS), end = take) }
    tap(take, millisSinceLastTap = QUICK_TAP_MILLIS)

    assertEquals(listOf("Take"), fixture.taps)
  }

  private fun ComposeUiTest.show(content: DoseAnswerContentState, fontScale: Float = 1f): DoseAnswerScreenFixture {
    mainClock.autoAdvance = false
    val fixture = DoseAnswerScreenFixture(content)
    with(fixture) { showScreen(fontScale) }
    advance(WHOLE_STEP_MILLIS)
    return fixture
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.tap(label: String) = tap(centerOf(label))

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.tap(position: Offset, millisSinceLastTap: Long = 0) {
  onRoot().performTouchInput {
    advanceEventTime(millisSinceLastTap)
    click(position)
  }
  waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.countOf(label: String) = onAllNodesWithText(label).fetchSemanticsNodes().size

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.centerOf(label: String) = onNodeWithText(label).fetchSemanticsNode().boundsInRoot.center

@OptIn(ExperimentalTestApi::class)
private fun runWithoutAnimations(test: suspend ComposeUiTest.() -> Unit) =
  runComposeUiTest(ComposeUiTestConfig(effectContext = AnimationsOff)) { test() }
