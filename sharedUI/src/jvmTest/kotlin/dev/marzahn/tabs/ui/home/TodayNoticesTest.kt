package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TodayNoticesTest {
  private var hasScreenReaderLeftClose = false
  private var shown by mutableStateOf(HomeNotices(restoredDataFrom = LocalDateTime(2026, 12, 15, 2, 0)))

  @Test
  fun theRestoreNoticeStaysWholeUntilTheScreenReaderHasFollowedFocusToTheFirstGroup() = runComposeUiTest {
    showToday(MorningGroup)
    tapCloseAndHoldTheClock()
    assertCanTakeFocusBeforeItHasIt(nextItem = "08:00")
    assertNoticeWaitsForTheScreenReader(nextItem = "08:00")
  }

  @Test
  fun theRestoreNoticeStaysWholeUntilTheScreenReaderHasFollowedFocusToTheNextNotice() = runComposeUiTest {
    shown = shown.copy(notificationsOff = true)
    showToday(MorningGroup)
    tapCloseAndHoldTheClock()
    assertCanTakeFocusBeforeItHasIt(nextItem = "Notifications are off")
    assertNoticeWaitsForTheScreenReader(nextItem = "Notifications are off")
  }

  @Test
  fun theRestoreNoticeStaysWholeUntilTheScreenReaderHasFollowedFocusToTheArchivedText() = runComposeUiTest {
    showToday(HomeBody.AllArchived)
    tapCloseAndHoldTheClock()
    assertCanTakeFocusBeforeItHasIt(nextItem = "archived")
    assertNoticeWaitsForTheScreenReader(nextItem = "archived")
  }

  @Test
  fun theLowStockWarningIsBelowTheNoticesAndIsTheNextItemAfterClose() = runComposeUiTest {
    showToday(MorningGroup.copy(lowStocks = listOf(ExamplinUsedUp)))
    assertTrue(topOf(LOW_STOCK_TITLE) > topOf("Close"), "The warning is above the notice")
    assertTrue(topOf(LOW_STOCK_TITLE) < topOf("08:00"), "The warning is below the first group")

    tapCloseAndHoldTheClock()
    assertCanTakeFocusBeforeItHasIt(nextItem = LOW_STOCK_TITLE)
    assertNoticeWaitsForTheScreenReader(nextItem = LOW_STOCK_TITLE)
  }

  @Test
  fun aFirstGroupBelowTheScreenIsBroughtUpForTheScreenReaderWhileCloseStays() = runComposeUiTest {
    showToday(MorningGroup, LargeTextOnAShortScreen)
    onNodeWithText("08:00").assertDoesNotExist()
    tapCloseAndHoldTheClock()
    assertNoticeWaitsForTheScreenReader(nextItem = "08:00")
  }

  @Test
  fun theRestoreNoticeStillGoesWhenTheUserScrollsWhileTheNextItemIsBroughtUp() = runComposeUiTest {
    showToday(MorningGroup, LargeTextOnAShortScreen)
    tapCloseAndHoldTheClock()
    val closeBeforeTheScroll = topOf("Close")
    mainClock.advanceTimeUntil { topOf("Close") < closeBeforeTheScroll }
    val closeWhenTheUserScrolls = topOf("Close")
    onRoot().performTouchInput { swipeDown(endY = height / 3f) }
    assertTrue(topOf("Close") > closeWhenTheUserScrolls, "The user's scroll didn't take over")
    hasScreenReaderLeftClose = true
    mainClock.autoAdvance = true
    waitForIdle()
    onNodeWithText("Close").assertDoesNotExist()
    onNode(hasText("08:00") and isFocused()).assertExists()
  }

  @Test
  fun theArchivedTextCanBeScrolledBackToItsTopOnceANoticeGoesWithoutClose() = runComposeUiTest {
    shown = HomeNotices(notificationsOff = true)
    showToday(HomeBody.AllArchived, LargeTextOnAShortScreen)
    onNodeWithText("archived", substring = true).performScrollTo()
    shown = HomeNotices()
    onNodeWithTag(EMPTY_TODAY_PILL_BADGE_TAG).assertIsNotDisplayed()
    onRoot().performTouchInput { swipeDown() }
    onNodeWithTag(EMPTY_TODAY_PILL_BADGE_TAG).assertIsDisplayed()
  }

  private fun ComposeUiTest.tapCloseAndHoldTheClock() {
    onNodeWithText("Close").performScrollTo()
    mainClock.autoAdvance = false
    onNodeWithText("Close").performClick()
    mainClock.advanceTimeByFrame()
  }

  private fun ComposeUiTest.assertNoticeWaitsForTheScreenReader(nextItem: String) {
    val focusedNextItem = hasText(nextItem, substring = true) and isFocused()
    mainClock.advanceTimeBy(TIME_FOR_FOCUS_TO_MOVE_MS)
    onNode(focusedNextItem).assertExists()
    onNodeWithText("Close").assertIsDisplayed()
    onNodeWithText("Restored from Android's backup", substring = true).assertExists()

    hasScreenReaderLeftClose = true
    mainClock.autoAdvance = true
    waitForIdle()
    onNodeWithText("Close").assertDoesNotExist()
    onNode(focusedNextItem).assertExists()
  }

  private fun ComposeUiTest.showToday(body: HomeBody, screen: Screen = Screen(DpSize(400.dp, 700.dp), fontScale = 1f)) {
    setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, screen.fontScale)) {
        TabsTheme {
          HomeLoadedContent(
            notices = todayNotices(
              shown = shown,
              is24Hour = true,
              onCloseRestoreNotice = { shown = shown.copy(restoredDataFrom = null) },
              findItemUnderScreenReader = { ItemUnderScreenReader { !hasScreenReaderLeftClose } },
            ),
            state = HomeUiState.Content(today = Today, notices = shown, body = body),
            listState = rememberLazyListState(),
            is24Hour = true,
            listNavigation = TodayListNavigation(onLogIntake = {}, onEditIntake = {}, onAddRefill = {}),
            noticeActions = NoticeActions({}, {}, {}),
            onDoseClick = {},
            modifier = Modifier.size(screen.size),
          )
        }
      }
    }
  }

  private class Screen(val size: DpSize, val fontScale: Float)

  private companion object {
    const val TIME_FOR_FOCUS_TO_MOVE_MS = 1_000L
    const val LOW_STOCK_TITLE = "1 medication is running low"
    val ExamplinUsedUp = LowStock(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      reason = LowStockReason.UsedUp(StockLevel.NoneLeft),
    )
    val LargeTextOnAShortScreen = Screen(DpSize(400.dp, 300.dp), fontScale = 2f)
    val Today = LocalDate(2026, 12, 23)
    val MorningGroup = HomeBody.Schedule(
      groups = listOf(
        HomeDoseGroup(
          key = "morning",
          dueAt = LocalDateTime(2026, 12, 23, 8, 0),
          isYesterday = false,
          hasDueDose = false,
          doses = emptyList(),
        ),
      ),
      asNeededMedications = emptyList(),
      nextMedications = emptyList(),
      showNoDosesToday = false,
      lowStocks = emptyList(),
    )
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.topOf(text: String) = onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertCanTakeFocusBeforeItHasIt(nextItem: String) {
  onNode(hasText(nextItem, substring = true) and isFocusable() and isNotFocused()).assertExists()
}
