package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertTrue

private val Taken = RowStatus(DoseMark.Taken, "Taken 13:05")
private val Skipped = RowStatus(DoseMark.Skipped, "Skipped")

@OptIn(ExperimentalTestApi::class)
class DoseRowCardTest {
  @Test
  fun aChangedAnswerSlidesInWhileTheOldOneGoesOut() = runComposeUiTest {
    var status by mutableStateOf(Taken)
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        DoseRowCard(
          text = RowText("Placebrin 1 mg", "1 tablet"),
          mark = status.mark,
          status = status,
          shape = segmentedItemShape(0, 1),
          interaction = RowInteraction.None,
        )
      }
    }
    advanceToTheEnd()
    val takenAtRest = leftOf(Taken)

    status = Skipped
    advance(MID_CHANGE_MILLIS)
    val takenMidChange = leftOf(Taken)
    val skippedMidChange = leftOf(Skipped)
    advanceToTheEnd()

    assertTrue(takenMidChange > takenAtRest, "the old answer went from $takenAtRest to $takenMidChange")
    assertTrue(skippedMidChange > leftOf(Skipped), "the new answer came from $skippedMidChange")
    onNodeWithText(Taken.text, useUnmergedTree = true).assertDoesNotExist()
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.leftOf(status: RowStatus): Float =
  onNodeWithText(status.text, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
