package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import kotlin.time.Duration.Companion.seconds

internal val TypingPause = 1.seconds

internal interface ScreenReader {
  val isExploringByTouch: Boolean

  fun moveToFocusedItem()

  fun announce(text: String)
}

@Composable
internal expect fun rememberScreenReader(): ScreenReader
