package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AnsweredDoseFocusTest {
  private var state by mutableStateOf(todayWithExamplin(DoseDisplayState.Due, isSheetOpen = true))
  private val reader = ExploringScreenReader()

  @Test
  fun theScreenReaderGoesToTheDoseThatWasAnswered() = runComposeUiTest {
    showToday()
    state = todayWithExamplin(DoseDisplayState.Skipped, isSheetOpen = false)
    waitForIdle()
    mainClock.advanceTimeBy(LONGER_THAN_THE_LONGEST_WAIT_MS)
    doseRow().assertIsFocused()
    assertEquals(1, reader.moves)
  }

  @Test
  fun theScreenReaderGoesToTheAnsweredDoseAlsoWhenALowStockWarningComesAboveIt() = runComposeUiTest {
    showToday(ScreenWithTheDoseAtItsBottom)
    doseRow().assertIsDisplayed()
    state = todayWithExamplin(DoseDisplayState.Skipped, isSheetOpen = false, lowStocks = listOf(examplinUsedUp))
    waitForIdle()
    mainClock.advanceTimeBy(LONGER_THAN_THE_LONGEST_WAIT_MS)
    doseRow().assertIsFocused().assertIsDisplayed()
  }

  @Test
  fun theScreenReaderGoesToTheAnsweredDoseAlsoWhenALowStockWarningComesBetweenANoticeAndTheDoses() = runComposeUiTest {
    val notices = HomeNotices(notificationsOff = true)
    val earlierGroups = listOf(samplinSkippedAtSix)
    state = todayWithExamplin(
      doseState = DoseDisplayState.Due,
      isSheetOpen = true,
      notices = notices,
      earlierGroups = earlierGroups,
    )
    showToday(ScreenWithTheDoseAtItsBottomBelowANotice)
    doseRow().assertIsDisplayed()
    state = todayWithExamplin(
      doseState = DoseDisplayState.Skipped,
      isSheetOpen = false,
      lowStocks = listOf(examplinUsedUp),
      notices = notices,
      earlierGroups = earlierGroups,
    )
    waitForIdle()
    mainClock.advanceTimeBy(LONGER_THAN_THE_LONGEST_WAIT_MS)
    doseRow().assertIsFocused().assertIsDisplayed()
  }

  @Test
  fun theScreenReaderStaysWhereItLandsWhenTheSheetIsClosedWithoutAnAnswer() = runComposeUiTest {
    showToday()
    state = todayWithExamplin(DoseDisplayState.Due, isSheetOpen = false)
    waitForIdle()
    mainClock.advanceTimeBy(LONGER_THAN_THE_LONGEST_WAIT_MS)
    doseRow().assertIsNotFocused()
    assertEquals(0, reader.moves)
  }

  private fun ComposeUiTest.doseRow() =
    onNode(hasContentDescription("Examplin, 1 tablet", substring = true) and hasClickAction())

  private fun ComposeUiTest.showToday(screen: DpSize = DpSize(400.dp, 700.dp)) {
    val focus = AnsweredDoseFocus(reader)
    setContent {
      TabsTheme {
        HomeLoadedContent(
          notices = todayNotices(state.notices, is24Hour = true, onCloseRestoreNotice = {}),
          noticeActions = NoticeActions({}, {}, {}),
          state = state,
          onDoseClick = {},
          listState = rememberLazyListState(),
          is24Hour = true,
          listNavigation = TodayListNavigation(onLogIntake = {}, onEditIntake = {}, onAddRefill = {}),
          onRestoreBackup = {},
          modifier = Modifier.size(screen),
          answeredDoseFocus = focus,
        )
      }
    }
    waitForIdle()
  }

  private class ExploringScreenReader : ScreenReader {
    var moves = 0
      private set
    override val isExploringByTouch = true

    override fun moveToFocusedItem() {
      moves++
    }

    override fun announce(text: String) = Unit
  }

  private companion object {
    const val LONGER_THAN_THE_LONGEST_WAIT_MS = 3_000L
    val ScreenWithTheDoseAtItsBottom = DpSize(400.dp, 140.dp)
    val ScreenWithTheDoseAtItsBottomBelowANotice = DpSize(400.dp, 400.dp)
  }
}
