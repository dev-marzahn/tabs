package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable

internal interface ScreenReader {
  val isExploringByTouch: Boolean

  fun moveToFocusedItem()

  fun announce(text: String)
}

@Composable
internal expect fun rememberScreenReader(): ScreenReader
