package dev.marzahn.tabs.android

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class LatestStarted<T : Any>(private val onReplaced: (T) -> Unit = {}) {
  private val showing = mutableListOf<T>()
  private val latest = MutableStateFlow<T?>(null)
  val current: StateFlow<T?> = latest.asStateFlow()

  fun follow(lifecycle: Lifecycle, screen: T) = lifecycle.addObserver(
    object : DefaultLifecycleObserver {
      override fun onStart(owner: LifecycleOwner) {
        showing += screen
        val earlier = latest.value
        if (earlier === screen) return
        earlier?.let(onReplaced)
        latest.value = screen
      }

      override fun onStop(owner: LifecycleOwner) {
        showing -= screen
      }

      override fun onDestroy(owner: LifecycleOwner) {
        latest.compareAndSet(screen, showing.lastOrNull())
      }
    },
  )
}
