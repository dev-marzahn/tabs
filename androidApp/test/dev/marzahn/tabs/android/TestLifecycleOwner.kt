package dev.marzahn.tabs.android

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

internal class TestLifecycleOwner : LifecycleOwner {
  private val registry = LifecycleRegistry.createUnsafe(this)

  override val lifecycle: Lifecycle
    get() = registry

  fun moveTo(state: Lifecycle.State) {
    registry.currentState = state
  }
}
