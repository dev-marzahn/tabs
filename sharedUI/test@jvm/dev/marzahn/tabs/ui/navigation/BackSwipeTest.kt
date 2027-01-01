package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
