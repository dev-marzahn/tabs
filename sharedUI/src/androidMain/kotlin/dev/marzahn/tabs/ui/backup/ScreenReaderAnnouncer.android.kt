package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

@Suppress("DEPRECATION")
@Composable
internal actual fun rememberScreenReaderAnnouncer(): (String) -> Unit {
  val view = LocalView.current
  return remember(view) { { text -> view.announceForAccessibility(text) } }
}
