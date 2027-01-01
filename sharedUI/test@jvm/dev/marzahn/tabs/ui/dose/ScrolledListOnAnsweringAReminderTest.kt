package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.dose.DoseAnswerScreenFixture.Companion.dosesToAnswer
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class ScrolledListOnAnsweringAReminderTest {
  private var activity by mutableStateOf<SaveableStateRegistry?>(activityWith(savedState = null))

  @Test
  fun atALargeFontSizeTheTopBarKeepsItsScrolledColourWhenThePhoneIsTurned() = runComposeUiTest {
    showDosesInLargeFont()
    val atTheTop = topBarColour()

    onNode(hasScrollAction()).performTouchInput { swipeUp() }
    val scrolled = topBarColour()
    assertNotEquals(atTheTop, scrolled)

    turnThePhone()
    assertEquals(scrolled, topBarColour())
  }

  @Test
  fun aPhoneTurnedWhileTheLastAnswersMoveShowsAllAnsweredUnderAnUnscrolledTopBar() = runComposeUiTest {
    showDosesInLargeFont()
    val atTheTop = topBarColour()
    onNode(hasScrollAction()).performTouchInput { swipeUp() }
    waitForIdle()

    mainClock.autoAdvance = false
    onNodeWithText("Take all").performClick()
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("All answered").assertDoesNotExist()
    assertNotEquals(atTheTop, topBarColour())

    mainClock.autoAdvance = true
    turnThePhone()
    onNodeWithText("All answered").assertExists()
    assertEquals(atTheTop, topBarColour())
  }

  private fun ComposeUiTest.showDosesInLargeFont() {
    val fixture = DoseAnswerScreenFixture(
      dosesToAnswer("Examplin 10 mg", "Demoxil 250 mg", "Placebrin 1 mg", "Testamol 5 mg", "Samplex 2 mg"),
    )
    setContent {
      activity?.let { savedState ->
        CompositionLocalProvider(LocalSaveableStateRegistry provides savedState) { fixture.Screen(fontScale = 2f) }
      }
    }
  }

  private fun ComposeUiTest.turnThePhone() {
    val savedState = activity?.performSave()
    activity = null
    waitForIdle()
    activity = activityWith(savedState)
    waitForIdle()
  }

  private fun activityWith(savedState: Map<String, List<Any?>>?) = SaveableStateRegistry(savedState) { true }

  private fun ComposeUiTest.topBarColour(): Color {
    waitForIdle()
    return onRoot().captureToImage().toPixelMap()[0, 0]
  }
}
