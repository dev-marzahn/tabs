package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MovingScreensTest {
  @Test
  fun aScreenOpensFromTheEndSideWhileTheOldOneLeavesToTheStart() = runWithScreens {
    open("Second")
    advance(2 * FRAME_MILLIS)
    val start = leftOf("Second")
    assertBetween(0f, windowWidth, start)

    advance(MID_CHANGE_MILLIS)
    assertBetween(0f, start, leftOf("Second"))
    assertBetween(-windowWidth, 0f, leftOf("First"))

    advanceToTheEnd()
    assertShownAlone("Second")
  }

  @Test
  fun aScreenThatIsSlowToComposeStillShowsItsStart() = runWithScreens {
    millisToComposeAScreen = 10 * FRAME_MILLIS

    open("Second")
    advance(millisToComposeAScreen + 4 * FRAME_MILLIS)

    assertBetween(windowWidth / 8, windowWidth / 4, leftOf("Second"))
    assertBetween(-windowWidth / 8, 0f, leftOf("First"))
  }

  @Test
  fun goingBackMirrorsOpening() = runWithScreens {
    openWithoutWatching("Second")

    goBack()
    advance(2 * FRAME_MILLIS)
    val start = leftOf("First")
    assertBetween(-windowWidth, 0f, start)

    advance(MID_CHANGE_MILLIS)
    assertBetween(start, 0f, leftOf("First"))
    assertBetween(0f, windowWidth, leftOf("Second"))

    advanceToTheEnd()
    assertShownAlone("First")
  }

  @Test
  fun goingBackBeforeAScreenHasOpenedReturnsToTheOldOne() = runWithScreens {
    listOf(0L, FRAME_MILLIS, MID_CHANGE_MILLIS).forEach { millisOpen ->
      open("Second")
      advance(millisOpen)
      goBack()
      advanceToTheEnd()

      assertShownAlone("First")
    }
  }

  @Test
  fun aSecondTapWhileAScreenOpensDoesNotOpenItTwice() = runWithScreens {
    tapUpperHalf()
    advance(MID_CHANGE_MILLIS)
    tapUpperHalf()
    advanceToTheEnd()

    assertEquals(listOf("First", "First+"), openScreens)
  }

  @Test
  fun aSecondTapWhileAScreenClosesClosesOnlyOne() = runWithScreens {
    openWithoutWatching("Second")
    openWithoutWatching("Third")

    tapLowerHalf()
    advance(MID_CHANGE_MILLIS)
    tapLowerHalf()
    advanceToTheEnd()

    assertEquals(listOf("First", "Second"), openScreens)
  }

  @Test
  fun withAnimationsOffAScreenIsThereAtOnce() = runWithScreens(AnimationsOff) {
    open("Second")
    advance(SWITCH_MILLIS)
    assertShownAlone("Second")

    goBack()
    advance(SWITCH_MILLIS)
    assertShownAlone("First")
  }

  private fun ComposeUiTest.tapUpperHalf() = tapAtHeight(0.25f)

  private fun ComposeUiTest.tapLowerHalf() = tapAtHeight(0.75f)

  private fun ComposeUiTest.tapAtHeight(share: Float) =
    onRoot().performTouchInput { click(Offset(width / 2f, height * share)) }
}
