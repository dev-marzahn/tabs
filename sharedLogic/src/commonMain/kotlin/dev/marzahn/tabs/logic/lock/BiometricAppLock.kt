package dev.marzahn.tabs.logic.lock

import dev.marzahn.tabs.logic.lock.PromptAnswer.BiometricGone
import dev.marzahn.tabs.logic.lock.PromptAnswer.Confirmed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val timeAwayBeforeLocking = 1.minutes

class BiometricAppLock(
  storage: AppLockStorage,
  private val owner: OwnerPrompt,
  private val timeSource: TimeSource,
) : AppLock {
  private val state = AppLockState(storage)
  private val means = MutableStateFlow(owner.unlockMeans())
  private val onePromptAtATime = Mutex()
  private var awaySince: TimeMark? = null

  override val isOn = state.isOn
  override val isLocked = state.isLocked
  override val unlockMeans = means.asStateFlow()
  override val isTurnedOffNoticeDue = state.isTurnedOffNoticeDue

  override suspend fun unlock(title: String): UnlockEnding = onePromptAtATime.withLock {
    when {
      !isLocked.value -> Confirmed
      readMeans() == UnlockMeans.NoScreenLock -> {
        state.changeEvenIfNotKept(KeptAppLock.TurnedItselfOff)
        UnlockEnding.LockTurnedItselfOff
      }
      else -> confirmOwner(title)
    }
  }

  override suspend fun turnOn(words: TurnOnWords): ChangeEnding = onePromptAtATime.withLock {
    when {
      isOn.value -> Confirmed
      readMeans() != UnlockMeans.UsableBiometric -> BiometricGone
      else -> changeOnceConfirmed(owner.askForBiometric(words), KeptAppLock.On)
    }
  }

  override suspend fun turnOff(title: String): ChangeEnding = onePromptAtATime.withLock {
    when {
      !isOn.value -> Confirmed
      readMeans() == UnlockMeans.NoScreenLock -> changeOnceConfirmed(Confirmed, KeptAppLock.Off)
      else -> changeOnceConfirmed(confirmOwner(title), KeptAppLock.Off)
    }
  }

  override suspend fun turnedOffNoticeSeen() = onePromptAtATime.withLock {
    if (isTurnedOffNoticeDue.value) state.changeEvenIfNotKept(KeptAppLock.Off)
  }

  fun cameOnScreen() {
    readMeans()
    val timeAway = awaySince?.elapsedNow()
    awaySince = null
    if (timeAway != null && timeAway >= timeAwayBeforeLocking) lock()
  }

  fun wentOffScreen() {
    awaySince = timeSource.markNow()
  }

  fun lock() = state.lock()

  private fun readMeans(): UnlockMeans = owner.unlockMeans().also { means.value = it }

  private suspend fun confirmOwner(title: String): PromptAnswer {
    val answer = owner.askForBiometricOrScreenLock(title)
    if (answer == Confirmed) {
      state.open()
      if (awaySince != null) awaySince = timeSource.markNow()
    }
    return answer
  }

  private suspend fun changeOnceConfirmed(answer: PromptAnswer, lock: KeptAppLock): ChangeEnding = when {
    answer != Confirmed -> answer
    state.changeOnceKept(lock) -> Confirmed
    else -> ChangeEnding.NotKept
  }
}
