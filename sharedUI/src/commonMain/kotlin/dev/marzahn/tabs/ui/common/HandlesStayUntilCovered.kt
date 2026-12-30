package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import kotlinx.coroutines.flow.collectLatest

private const val FRAMES_UNTIL_THE_COVER_IS_DRAWN = 3

@Composable
internal fun HandlesStayUntilCovered(content: @Composable () -> Unit) {
  val window = LocalWindowInfo.current
  val windowLosingFocusLate = remember(window) { WindowLosingFocusLate(window) }
  LaunchedEffect(windowLosingFocusLate) { windowLosingFocusLate.followFocus() }
  CompositionLocalProvider(LocalWindowInfo provides windowLosingFocusLate, content = content)
}

private class WindowLosingFocusLate(private val window: WindowInfo) : WindowInfo by window {
  override var isWindowFocused by mutableStateOf(window.isWindowFocused)
    private set

  suspend fun followFocus() = snapshotFlow { window.isWindowFocused }.collectLatest { isFocused ->
    if (!isFocused) repeat(FRAMES_UNTIL_THE_COVER_IS_DRAWN) { withFrameNanos {} }
    isWindowFocused = isFocused
  }
}
