package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ScreenShownAtOnceTest {
  @Test
  fun aReminderTappedWhileTabsIsOpenShowsItsDosesWithoutMotion() = runComposeUiTest {
    val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))
    val backStack = mutableStateListOf<NavKey>(Home)
    val navigator = TabsNavigator().apply { attach(backStack) }
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        ScreensOf(navigator, rememberDecoratedNavEntries(backStack) { NavEntry(it) { route -> Page("$route") } })
      }
    }
    advanceToTheEnd()

    navigator.showAtOnce(doses)
    advance(SWITCH_MILLIS)

    assertShownAlone("$doses")
  }
}
