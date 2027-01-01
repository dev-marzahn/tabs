package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BackStackOpenedOnTest {
  private val dosesOfAReminder = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))

  @Test
  fun aRemindersDosesOpenWithTodayBehindThem() = assertOpens(dosesOfAReminder, listOf(Home, dosesOfAReminder))

  @Test
  fun firstRunOpensWithNothingBehindIt() = assertOpens(FirstRun, listOf(FirstRun))

  private fun assertOpens(route: TabsRoute, expected: List<NavKey>) = runComposeUiTest {
    var opened = emptyList<NavKey>()
    setContent { opened = rememberBackStackOpenedOn(route).toList() }
    waitForIdle()
    assertEquals(expected, opened)
  }
}
