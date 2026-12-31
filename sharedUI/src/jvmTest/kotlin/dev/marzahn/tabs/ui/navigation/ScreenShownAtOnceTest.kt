package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ScreenShownAtOnceTest {
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))
  private val backStack = mutableStateListOf<NavKey>(Home)
  private val navigator = TabsNavigator().apply { attach(backStack) }
  private val screensStarted = mutableListOf<NavKey>()

  @Test
  fun aReminderTappedWhileTabsIsOpenShowsItsDosesWithoutMotion() = runComposeUiTest {
    showScreens()

    tapReminder()

    assertShownAlone("$doses")
  }

  @Test
  fun aReminderTappedAgainLeavesItsDosesAsTheyAre() = runComposeUiTest {
    showScreens()

    repeat(2) { tapReminder() }

    assertEquals(listOf<NavKey>(Home, doses), backStack.toList())
    assertEquals(listOf<NavKey>(Home, doses), screensStarted)
  }

  private fun ComposeUiTest.showScreens() {
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        val entries = rememberDecoratedNavEntries(backStack) {
          NavEntry(it) { route ->
            remember { screensStarted.add(route) }
            Page("$route")
          }
        }
        ScreensOf(navigator, entries)
      }
    }
    advanceToTheEnd()
  }

  private fun ComposeUiTest.tapReminder() {
    navigator.showAtOnce(doses)
    advance(SWITCH_MILLIS)
  }
}
