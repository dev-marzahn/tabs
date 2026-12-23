package dev.marzahn.tabs.logic.lock

import dev.marzahn.tabs.logic.lock.PromptAnswer.BiometricGone
import dev.marzahn.tabs.logic.lock.PromptAnswer.Cancelled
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
  private val biometricPossible = MutableStateFlow(owner.isBiometricPossible())
  private val onePromptAtATime = Mutex()
  private var awaySince: TimeMark? = null
  private var timesLeft = 0

  override val isOn = state.isOn
  override val isLocked = state.isLocked
  override val isAskDue = state.isAskDue
  override val unlockMeans = means.asStateFlow()
  override val isBiometricPossible = biometricPossible.asStateFlow()
  override val isTurnedOffNoticeDue = state.isTurnedOffNoticeDue

  override suspend fun unlock(title: String): UnlockEnding {
    state.askStarted()
    return onePromptAtATime.withLock {
      when {
        !isLocked.value -> Confirmed
        readMeans() == UnlockMeans.NoScreenLock -> {
          state.changeEvenIfNotKept(KeptAppLock.TurnedItselfOff)
          UnlockEnding.LockTurnedItselfOff
        }
        else -> confirmOwner(title)
      }
    }
  }

  override suspend fun turnOn(words: TurnOnWords): ChangeEnding = onePromptAtATime.withLock {
    when {
      isOn.value -> Confirmed
      readMeans() != UnlockMeans.UsableBiometric -> BiometricGone
      else -> {
        val answer = owner.askForBiometric(words)
        readMeansUnlessSensorStopped()
        state.changeOnceConfirmed(answer, KeptAppLock.On)
      }
    }
  }

  override suspend fun turnOff(title: String): ChangeEnding = onePromptAtATime.withLock {
    when {
      !isOn.value -> Confirmed
      readMeans() == UnlockMeans.NoScreenLock -> state.changeOnceConfirmed(Confirmed, KeptAppLock.Off)
      else -> state.changeOnceConfirmed(confirmOwnerOrCancelOnceTabsWasLeft(title), KeptAppLock.Off)
    }
  }

  override suspend fun turnedOffNoticeSeen() = onePromptAtATime.withLock {
    if (isTurnedOffNoticeDue.value) state.changeEvenIfNotKept(KeptAppLock.Off)
  }

  fun cameOnScreen() {
    readMeans()
    val timeAway = awaySince?.elapsedNow() ?: return
    awaySince = null
    when {
      timeAway >= timeAwayBeforeLocking -> state.lock()
      isLocked.value -> lock()
    }
  }

  fun wentOffScreen() {
    timesLeft++
    awaySince = timeSource.markNow()
  }

  fun lock() {
    val isAskingToUnlock = isLocked.value && onePromptAtATime.isLocked
    if (!isAskingToUnlock) state.lock()
  }

  private fun readMeans(): UnlockMeans {
    biometricPossible.value = owner.isBiometricPossible()
    return owner.unlockMeans().also { means.value = it }
  }

  private fun readMeansUnlessSensorStopped() {
    val hasSensorStopped = owner.unlockMeans() == UnlockMeans.NoUsableBiometric
    if (!hasSensorStopped) readMeans()
  }

  private suspend fun confirmOwner(title: String): PromptAnswer {
    val answer = owner.askForBiometricOrScreenLock(title)
    if (answer == Confirmed) {
      state.open()
      if (awaySince != null) awaySince = timeSource.markNow()
    }
    return answer
  }

  private suspend fun confirmOwnerOrCancelOnceTabsWasLeft(title: String): PromptAnswer {
    val timesLeftBefore = timesLeft
    val answer = confirmOwner(title)
    val wasTabsLeft = timesLeft > timesLeftBefore || isLocked.value
    return if (answer != Confirmed && wasTabsLeft) Cancelled else answer
  }
}

private suspend fun AppLockState.changeOnceConfirmed(answer: PromptAnswer, lock: KeptAppLock): ChangeEnding = when {
  answer != Confirmed -> answer
  changeOnceKept(lock) -> Confirmed
  else -> ChangeEnding.NotKept
}
