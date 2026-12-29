package dev.marzahn.tabs.logic.lock

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

internal class AppLockState(private val storage: AppLockStorage) {
  private val keptAtStart = storage.read()
  private val on = MutableStateFlow(keptAtStart == KeptAppLock.On)
  private val noticeDue = MutableStateFlow(keptAtStart == KeptAppLock.TurnedItselfOff)
  private val locked = MutableStateFlow(on.value)
  private val askDue = MutableStateFlow(locked.value)

  val isOn = on.asStateFlow()
  val isLocked = locked.asStateFlow()
  val isAskDue = askDue.asStateFlow()
  val isTurnedOffNoticeDue = noticeDue.asStateFlow()

  fun lock() {
    locked.value = on.value
    askDue.value = on.value
  }

  fun open() {
    locked.value = false
    askDue.value = false
  }

  fun askStarted() {
    askDue.value = false
  }

  suspend fun changeOnceKept(lock: KeptAppLock): Boolean = withContext(NonCancellable) {
    storage.keep(lock).also { isKept -> if (isKept) change(lock) }
  }

  suspend fun changeEvenIfNotKept(lock: KeptAppLock) = withContext(NonCancellable) {
    change(lock)
    storage.keep(lock)
  }

  private fun change(lock: KeptAppLock) {
    on.value = lock == KeptAppLock.On
    noticeDue.value = lock == KeptAppLock.TurnedItselfOff
    open()
  }
}
