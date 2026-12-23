package dev.marzahn.tabs.ui.common

import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun rememberScreenReader(): ScreenReader {
  val view = LocalView.current
  return remember(view) { AndroidScreenReader(view) }
}

private class AndroidScreenReader(private val view: View) : ScreenReader {
  private val accessibility = view.context.getSystemService(AccessibilityManager::class.java)

  override val isExploringByTouch get() = accessibility.isTouchExplorationEnabled

  @Suppress("DEPRECATION")
  override fun announce(text: String) = view.announceForAccessibility(text)
}
