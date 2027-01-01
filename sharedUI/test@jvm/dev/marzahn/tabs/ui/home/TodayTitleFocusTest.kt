package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TodayTitleFocusTest {
  private val titleFocus = ScreenTitleFocus()
  private var readerMoves = 0
  private var isReaderBackOnToday = false

  @Test
  fun theTitleTakesFocusOnceTheScreenReaderIsBackOnToday() = runComposeUiTest {
    mainClock.autoAdvance = false
    showToday(isExploringByTouch = true)
    mainClock.advanceTimeBy(TIME_THE_SHEET_NEEDS_TO_CLOSE_MS)
    onNodeWithText("Today").assertIsNotFocused()

    isReaderBackOnToday = true
    mainClock.advanceTimeBy(TIME_FOR_FOCUS_TO_MOVE_MS)

    onNodeWithText("Today").assertIsFocused()
    assertEquals(1, readerMoves)
  }

  @Test
  fun theTitleTakesFocusWhenTheScreenReaderLandsNowhere() = runComposeUiTest {
    showToday(isExploringByTouch = true)
    mainClock.advanceTimeBy(LONGER_THAN_THE_LONGEST_WAIT_MS)
    onNodeWithText("Today").assertIsFocused()
  }

  @Test
  fun withoutAScreenReaderFocusStays() = runComposeUiTest {
    isReaderBackOnToday = true
    showToday(isExploringByTouch = false)
    onNodeWithText("Today").assertIsNotFocused()
    assertEquals(0, readerMoves)
  }

  private fun ComposeUiTest.showToday(isExploringByTouch: Boolean) {
    val reader = object : ScreenReader {
      override val isExploringByTouch = isExploringByTouch

      override fun moveToFocusedItem() {
        readerMoves++
      }

      override fun announce(text: String) = Unit
    }
    val todayTitleFocus = TodayTitleFocus(reader, titleFocus) {
      if (isReaderBackOnToday) ItemUnderScreenReader { true } else null
    }
    titleFocus.titleAppeared()
    setContent {
      Text("Today", modifier = Modifier.focusRequester(titleFocus.requester).focusable())
      LaunchedEffect(Unit) { todayTitleFocus.moveOnceReaderIsBackOnToday() }
    }
  }

  private companion object {
    const val TIME_THE_SHEET_NEEDS_TO_CLOSE_MS = 500L
    const val TIME_FOR_FOCUS_TO_MOVE_MS = 200L
    const val LONGER_THAN_THE_LONGEST_WAIT_MS = 3_000L
  }
}
