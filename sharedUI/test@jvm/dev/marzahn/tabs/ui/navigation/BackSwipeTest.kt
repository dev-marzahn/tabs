package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class BackSwipeTest {
  @Test
  fun theBackSwipeMovesTheScreenToTheEndSideAndShrinksItOverOneLyingStill() = runWithScreens {
    openWithoutWatching("Second")

    backSwipe.halfway()

    assertBetween(0f, windowWidth, leftOf("Second"))
    assertBetween(0f, windowWidth, rightOf("Second") - leftOf("Second"))
    assertClose(0f, leftOf("First"))

    backSwipe.finish()
    advanceToTheEnd()

    assertEquals(listOf("First"), openScreens)
    assertShownAlone("First")
  }

  @Test
  fun aBackSwipeTakenBackReturnsTheScreen() = runWithScreens {
    openWithoutWatching("Second")

    backSwipe.halfway()
    backSwipe.takeBack()
    advanceToTheEnd()

    assertEquals(listOf("First", "Second"), openScreens)
    assertShownAlone("Second")
  }

  @Test
  fun withAnimationsOffTheBackSwipeSwitchesOnceTheFingerLetsGo() = runWithScreens(AnimationsOff) {
    openWithoutWatching("Second")

    backSwipe.halfway()
    assertClose(0f, leftOf("Second"))
    assertClose(windowWidth, rightOf("Second"))

    backSwipe.finish()
    advance(SWITCH_MILLIS)
    assertShownAlone("First")
  }

  @Test
  fun theBackSwipeRoundsTheCornersOfTheScreenThatLeaves() = runWithScreens {
    openWithoutWatching("Second")
    assertEquals(colourOf("Second"), cornerOf("Second"))

    backSwipe.halfway()

    assertNotEquals(colourOf("Second"), cornerOf("Second"))
    assertEquals(colourOf("Second"), middleOfTheStartEdgeOf("Second"))
  }

  @Test
  fun withAnimationsOffTheBackSwipeLeavesTheCornersSquare() = runWithScreens(AnimationsOff) {
    openWithoutWatching("Second")

    backSwipe.halfway()

    assertEquals(colourOf("Second"), cornerOf("Second"))
  }

  private fun ComposeUiTest.cornerOf(name: String): Color =
    pixelsOf(name).let { it[INSIDE_THE_EDGE, it.height - 1 - INSIDE_THE_EDGE] }

  private fun ComposeUiTest.middleOfTheStartEdgeOf(name: String): Color =
    pixelsOf(name).let { it[INSIDE_THE_EDGE, it.height / 2] }

  private fun ComposeUiTest.pixelsOf(name: String): PixelMap = onNodeWithTag(name).captureToImage().toPixelMap()

  private companion object {
    const val INSIDE_THE_EDGE = 2
  }
}
