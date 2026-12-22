package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.Lifecycle
import dev.marzahn.tabs.android.LatestStarted

class NotificationPermissionRelay {
  private val launchers = LatestStarted<() -> Unit>()
  private var listener: ((Boolean) -> Unit)? = null
  private var pendingResult: Boolean? = null

  fun bindTo(lifecycle: Lifecycle, launcher: () -> Unit) {
    pendingResult = null
    launchers.follow(lifecycle, launcher)
  }

  fun setResultListener(listener: ((Boolean) -> Unit)?) {
    this.listener = listener
    if (listener != null) {
      val pending = pendingResult
      if (pending != null) {
        pendingResult = null
        listener(pending)
      }
    }
  }

  fun request(): Boolean {
    pendingResult = null
    val activeLauncher = launchers.current.value ?: return false
    activeLauncher()
    return true
  }

  fun deliverResult(granted: Boolean) {
    val activeListener = listener
    if (activeListener != null) {
      activeListener(granted)
    } else {
      pendingResult = granted
    }
  }
}
