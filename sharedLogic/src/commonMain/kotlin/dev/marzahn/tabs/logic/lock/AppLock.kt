package dev.marzahn.tabs.logic.lock

import kotlinx.coroutines.flow.StateFlow

interface AppLock {
  val isOn: StateFlow<Boolean>
  val isLocked: StateFlow<Boolean>
  val isAskDue: StateFlow<Boolean>
  val unlockMeans: StateFlow<UnlockMeans>
  val isBiometricPossible: StateFlow<Boolean>
  val isTurnedOffNoticeDue: StateFlow<Boolean>

  suspend fun unlock(title: String): UnlockEnding

  suspend fun turnOn(words: TurnOnWords): ChangeEnding

  suspend fun turnOff(title: String): ChangeEnding

  suspend fun turnedOffNoticeSeen()
}

enum class UnlockMeans { UsableBiometric, NoBiometricSetUp, NoUsableBiometric, NoScreenLock }

data class TurnOnWords(val title: String, val text: String, val cancel: String)

sealed interface ChangeEnding {
  data object NotKept : ChangeEnding
}

sealed interface UnlockEnding {
  data object LockTurnedItselfOff : UnlockEnding
}

enum class PromptAnswer : ChangeEnding, UnlockEnding { Confirmed, NotRecognised, Cancelled, LockedOut, BiometricGone }
