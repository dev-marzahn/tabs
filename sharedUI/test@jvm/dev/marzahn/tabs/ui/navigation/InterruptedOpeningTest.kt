package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class InterruptedOpeningTest {
  @Test
  fun goingBackWhileAScreenOpensTurnsBothScreensAroundWhereTheyAre() = runWithScreens {
    open("Second")
    advance(MID_CHANGE_MILLIS)
    val first = leftOf("First")
    val second = leftOf("Second")
    assertBetween(-windowWidth, 0f, first)
    assertBetween(0f, windowWidth, second)

    goBack()
    advance(FRAME_MILLIS)
    val largestStep = windowWidth / 20
    assertBetween(first - largestStep, first + largestStep, leftOf("First"))
    assertBetween(second - largestStep, second + largestStep, leftOf("Second"))

    advance(MID_CHANGE_MILLIS)
    assertBetween(first, windowWidth / 8, leftOf("First"))
    assertBetween(second, windowWidth, leftOf("Second"))
  }
}
