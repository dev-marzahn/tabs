package dev.marzahn.tabs.ui.common

import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun rememberFindItemUnderScreenReader(): () -> ItemUnderScreenReader? {
  val view = LocalView.current
  return remember(view) {
    { view.nodeUnderScreenReader()?.let { node -> ItemUnderScreenReader { view.nodeUnderScreenReader() == node } } }
  }
}

private fun View.nodeUnderScreenReader(): AccessibilityNodeInfo? {
  val isScreenReaderOn = context.getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
  return if (isScreenReaderOn) {
    accessibilityNodeProvider?.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
  } else {
    null
  }
}
