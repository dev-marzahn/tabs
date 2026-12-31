package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test

private sealed class Step(val position: Int, val name: String) {
  data object Find : Step(position = 0, name = "Find")
  data object Details : Step(position = 1, name = "Details")
}

@OptIn(ExperimentalTestApi::class)
class MovingStepsTest {
  @Test
  fun aLaterStepOpensAndAnEarlierOneGoesBack() = runComposeUiTest {
    var step by mutableStateOf<Step>(Step.Find)
    val movement = PageMovement()
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        MovingSteps(step, positionOf = Step::position, movement) { Page(it.name) }
      }
    }
    advanceToTheEnd()

    step = Step.Details
    advance(2 * FRAME_MILLIS)
    assertBetween(0f, windowWidth, leftOf("Details"))

    advanceToTheEnd()
    step = Step.Find
    advance(2 * FRAME_MILLIS)
    assertBetween(-windowWidth, 0f, leftOf("Find"))
  }
}
