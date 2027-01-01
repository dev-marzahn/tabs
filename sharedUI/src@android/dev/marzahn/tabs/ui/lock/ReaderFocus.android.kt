package dev.marzahn.tabs.ui.lock

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription

@Composable
internal actual fun rememberReaderFocus(): Flow<ReaderFocus> {
  val view = LocalView.current
  val watch = remember(view) { ReaderFocusWatch(view) }
  DisposableEffect(view, watch) {
    val parent = view.parent as ViewGroup
    parent.accessibilityDelegate = watch
    onDispose { parent.accessibilityDelegate = null }
  }
  return watch.focus
}

private class ReaderFocusWatch(private val view: View) : View.AccessibilityDelegate() {
  private val events = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

  val focus = events.onSubscription { emit(Unit) }.map { currentFocus() }

  override fun onRequestSendAccessibilityEvent(host: ViewGroup, child: View, event: AccessibilityEvent): Boolean {
    events.tryEmit(Unit)
    return super.onRequestSendAccessibilityEvent(host, child, event)
  }

  private fun currentFocus(): ReaderFocus {
    val item = view.accessibilityNodeProvider.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
    return when {
      item == null -> ReaderFocus.NotOnScreen
      item.isFocused -> ReaderFocus.OnFocusedItem
      else -> ReaderFocus.OnAnotherItem
    }
  }
}
