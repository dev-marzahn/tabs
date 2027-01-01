package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.FullHeightBottomSheet
import dev.marzahn.tabs.ui.common.rememberFullHeightSheetState
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class HeldUntilSheetIsGoneTest {
  private var latest by mutableStateOf(todayWithExamplin(DoseDisplayState.Due, isSheetOpen = true))

  @Test
  fun anAnswerShowsOnTodayOnceTheSheetHasClosed() = runComposeUiTest {
    answerAndHoldTheClockWhileTheSheetCloses()
    onNodeWithText(SHEET).assertExists()
    onNodeWithText(BEFORE).assertExists()

    mainClock.autoAdvance = true
    assertTheAnswerShowsWithoutTheSheet()
  }

  @Test
  fun anAnswerShowsOnTodayAlsoWhenAFingerCatchesTheClosingSheet() = runComposeUiTest {
    answerAndHoldTheClockWhileTheSheetCloses()
    onNodeWithText(SHEET).performTouchInput {
      down(center)
      moveBy(Offset(0f, -2 * viewConfiguration.touchSlop))
      moveBy(Offset(0f, -viewConfiguration.touchSlop))
    }

    mainClock.autoAdvance = true
    assertTheAnswerShowsWithoutTheSheet()
  }

  private fun ComposeUiTest.answerAndHoldTheClockWhileTheSheetCloses() {
    setContent {
      TabsTheme {
        val sheetState = rememberFullHeightSheetState()
        val content = heldUntilSheetIsGone(latest, sheetState)
        Text(if (content.body == HomeBody.AllArchived) AFTER else BEFORE)
        if (content.doseSheet != null) {
          FullHeightBottomSheet({}, sheetState = sheetState) { Text(SHEET, Modifier.height(300.dp)) }
        }
      }
    }
    onNodeWithText(SHEET).assertIsDisplayed()

    mainClock.autoAdvance = false
    latest = latest.copy(body = HomeBody.AllArchived, doseSheet = null)
    mainClock.advanceTimeByFrame()
    mainClock.advanceTimeByFrame()
  }

  private fun ComposeUiTest.assertTheAnswerShowsWithoutTheSheet() {
    onNodeWithText(AFTER).assertIsDisplayed()
    onNodeWithText(SHEET).assertDoesNotExist()
  }

  private companion object {
    const val BEFORE = "Before the answer"
    const val AFTER = "After the answer"
    const val SHEET = "Dose sheet"
  }
}
