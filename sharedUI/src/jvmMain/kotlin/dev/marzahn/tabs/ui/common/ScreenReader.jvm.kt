package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberScreenReader(): ScreenReader = NoScreenReader

private object NoScreenReader : ScreenReader {
  override val isExploringByTouch = false

  override fun moveToFocusedItem() = Unit

  override fun announce(text: String) = Unit
}
