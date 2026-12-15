package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

class NotificationPermissionRelay {
  private var launcher: (() -> Unit)? = null
  private var listener: ((Boolean) -> Unit)? = null
  private var pendingResult: Boolean? = null

  fun bindTo(lifecycle: Lifecycle, launcher: () -> Unit) {
    bindLauncher(launcher)
    lifecycle.addObserver(
      object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
          unbindLauncher(launcher)
        }
      },
    )
  }

  fun bindLauncher(launcher: () -> Unit) {
    this.launcher = launcher
    pendingResult = null
  }

  fun unbindLauncher(launcher: () -> Unit) {
    if (this.launcher === launcher) {
      this.launcher = null
    }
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
    val activeLauncher = launcher ?: return false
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
