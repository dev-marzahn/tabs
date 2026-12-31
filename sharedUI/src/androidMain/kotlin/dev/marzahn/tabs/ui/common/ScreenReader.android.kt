package dev.marzahn.tabs.ui.common

import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull

@Composable
internal actual fun rememberScreenReader(): ScreenReader {
  val view = LocalView.current
  return remember(view) { AndroidScreenReader(view) }
}

private class AndroidScreenReader(private val view: View) : ScreenReader {
  private val accessibility = view.context.getSystemService(AccessibilityManager::class.java)

  override val isExploringByTouch get() = accessibility.isTouchExplorationEnabled

  override fun moveToFocusedItem() {
    val item = (view as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).find { it.isFocused }
    if (item != null) {
      view.accessibilityNodeProvider.performAction(item.id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }
  }

  @Suppress("DEPRECATION")
  override fun announce(text: String) = view.announceForAccessibility(text)
}

private val SemanticsNode.isFocused get() = config.getOrNull(SemanticsProperties.Focused) == true
