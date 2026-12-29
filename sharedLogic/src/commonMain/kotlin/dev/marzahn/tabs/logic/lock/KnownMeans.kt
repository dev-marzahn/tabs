package dev.marzahn.tabs.logic.lock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class KnownMeans(private val owner: OwnerPrompt) {
  private val means = MutableStateFlow(owner.unlockMeans())
  private val biometricPossible = MutableStateFlow(owner.isBiometricPossible())

  val unlockMeans = means.asStateFlow()
  val isBiometricPossible = biometricPossible.asStateFlow()

  fun read(): UnlockMeans {
    biometricPossible.value = owner.isBiometricPossible()
    return owner.unlockMeans().also { means.value = it }
  }

  fun readUnlessSensorStopped() {
    val hasSensorStopped = owner.unlockMeans() == UnlockMeans.NoUsableBiometric
    if (!hasSensorStopped) read()
  }
}
