package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.flow.first

internal class ScreenTitleFocus {
  val requester = FocusRequester()
  private var titlesOnScreen by mutableIntStateOf(0)

  fun titleAppeared() {
    titlesOnScreen++
  }

  fun titleGone() {
    titlesOnScreen--
  }

  suspend fun moveToTitleOnceShown(isScreenStillOpen: () -> Boolean) {
    snapshotFlow { titlesOnScreen > 0 || !isScreenStillOpen() }.first { it }
    untilLaidOut()
    if (isScreenStillOpen()) requester.requestFocus()
  }

  private suspend fun untilLaidOut() = withFrameNanos {}
}
