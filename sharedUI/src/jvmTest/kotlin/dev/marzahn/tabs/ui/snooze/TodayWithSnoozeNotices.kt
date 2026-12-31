package dev.marzahn.tabs.ui.snooze

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

internal const val SNOOZED = "Reminder snoozed. It comes back at 08:42."
internal const val FAILED = "Tabs couldn't snooze this reminder, so it may not come back. Try again."
internal const val TIME_TO_APPEAR_MS = 1_000L
internal const val LONGER_THAN_ANY_PASSING_SNACKBAR_MS = 30_000L

internal val eightOClock = LocalDateTime(2026, 12, 15, 8, 0)
internal val snoozed = SnoozeResult.Snoozed(LocalTime(8, 42), 1, emptyList(), emptyList())
internal val failed = SnoozeResult.Failed(alreadyMissed = emptyList())

@OptIn(ExperimentalTestApi::class)
internal class TodayWithSnoozeNotices {
  private val notices = SnoozeNotices()
  var isShown by mutableStateOf(true)
  var focusReturns = 0
    private set
  val unreadCount: Int
    get() = notices.unread.value.size

  fun post(result: SnoozeResult, dueAt: LocalDateTime = eightOClock) = notices.post(dueAt, result)

  fun forget(dueAt: LocalDateTime) = notices.forget(dueAt)

  fun showIn(test: ComposeUiTest) = test.setContent {
    TabsTheme {
      if (isShown) {
        val snackbars = remember { SnackbarLayers() }
        val unread by notices.unread.collectAsState()
        TabsSnackbarHost(snackbars)
        SnoozeNoticeEffect(
          unread = unread,
          is24Hour = true,
          snackbars = snackbars,
          returnFocus = { focusReturns++ },
          onAcknowledge = notices::acknowledge,
        )
      }
    }
  }
}
