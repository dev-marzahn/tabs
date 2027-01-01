package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.width
import dev.marzahn.tabs.ui.dose.DoseAnswerScreenFixture.Companion.oneDoseToAnswer
import dev.marzahn.tabs.ui.snooze.SnoozeResult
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SAVE_FAILED = "Couldn't save that change. Try again."

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SnoozeOnAnsweringAReminderTest {
  private val fixture = DoseAnswerScreenFixture(oneDoseToAnswer(isSnoozeOffered = true))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun snoozeAndTakeAllAreSideBySideAndEquallyWide() = runComposeUiTest {
    with(fixture) { showScreen() }

    val snooze = onNodeWithText("Snooze").getUnclippedBoundsInRoot()
    val takeAll = onNodeWithText("Take all").getUnclippedBoundsInRoot()
    assertEquals(snooze.top, takeAll.top)
    assertEquals(snooze.width, takeAll.width)
    assertTrue(snooze.right < takeAll.left)
  }

  @Test
  fun atFontScaleOneAndAHalfTakeAllIsAboveSnooze() = assertStackedAt(fontScale = 1.5f)

  @Test
  fun atFontScaleTwoTakeAllIsAboveSnooze() = assertStackedAt(fontScale = 2f)

  @Test
  fun withoutSnoozeTakeAllHasTheWholeWidth() = runComposeUiTest {
    with(fixture) { showScreen() }
    val left = onNodeWithText("Snooze").getUnclippedBoundsInRoot().left
    val right = onNodeWithText("Take all").getUnclippedBoundsInRoot().right

    with(fixture) { showContent(oneDoseToAnswer(isSnoozeOffered = false)) }

    onNodeWithText("Snooze").assertDoesNotExist()
    val takeAll = onNodeWithText("Take all").getUnclippedBoundsInRoot()
    assertEquals(left, takeAll.left)
    assertEquals(right, takeAll.right)
  }

  @Test
  fun anAnswerThatCouldNotBeSavedIsSaidAtOnceOverTheSnoozesFailure() = runComposeUiTest {
    with(fixture) {
      showScreen()
      failWith(SnoozeResult.Failed(alreadyMissed = emptyList()))
    }
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
    mainClock.autoAdvance = false

    fixture.failToSave()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    onNodeWithText(SNOOZE_FAILED).assertDoesNotExist()

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  private fun assertStackedAt(fontScale: Float) = runComposeUiTest {
    with(fixture) { showScreen(fontScale) }

    val snooze = onNodeWithText("Snooze").getUnclippedBoundsInRoot()
    val takeAll = onNodeWithText("Take all").getUnclippedBoundsInRoot()
    assertTrue(takeAll.bottom < snooze.top)
    assertEquals(takeAll.left, snooze.left)
    assertEquals(takeAll.right, snooze.right)
    assertLabelIsWhole("Snooze")
    assertLabelIsWhole("Take all")
  }

  private fun ComposeUiTest.assertLabelIsWhole(label: String) {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(label, useUnmergedTree = true)
      .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> val _ = read(layouts) }
    assertEquals(1, layouts.single().lineCount)
    assertFalse(layouts.single().didOverflowHeight)
  }
}
