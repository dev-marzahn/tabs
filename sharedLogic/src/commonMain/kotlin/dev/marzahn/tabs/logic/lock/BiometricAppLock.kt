package dev.marzahn.tabs.logic.lock

import dev.marzahn.tabs.logic.lock.PromptAnswer.BiometricGone
import dev.marzahn.tabs.logic.lock.PromptAnswer.Cancelled
import dev.marzahn.tabs.logic.lock.PromptAnswer.Confirmed
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

class BiometricAppLock(
  storage: AppLockStorage,
  private val owner: OwnerPrompt,
  timeSource: TimeSource,
) : AppLock {
  private val state = AppLockState(storage)
  private val means = KnownMeans(owner)
  private val onePromptAtATime = Mutex()
  private val timeAway = TimeAway(timeSource)
  private var timesLeft = 0

  override val isOn = state.isOn
  override val isLocked = state.isLocked
  override val isAskDue = state.isAskDue
  override val unlockMeans = means.unlockMeans
  override val isBiometricPossible = means.isBiometricPossible
  override val isTurnedOffNoticeDue = state.isTurnedOffNoticeDue

  override suspend fun unlock(title: String): UnlockEnding {
    state.askStarted()
    return onePromptAtATime.withLock {
      when {
        !isLocked.value -> Confirmed
        means.read() == UnlockMeans.NoScreenLock -> {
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
      means.read() != UnlockMeans.UsableBiometric -> BiometricGone
      else -> {
        val answer = owner.askForBiometric(words)
        means.readUnlessSensorStopped()
        state.changeOnceConfirmed(answer, KeptAppLock.On)
      }
    }
  }

  override suspend fun turnOff(title: String): ChangeEnding = onePromptAtATime.withLock {
    when {
      !isOn.value -> Confirmed
      means.read() == UnlockMeans.NoScreenLock -> state.changeOnceConfirmed(Confirmed, KeptAppLock.Off)
      else -> state.changeOnceConfirmed(confirmOwnerOrCancelOnceTabsWasLeft(title), KeptAppLock.Off)
    }
  }

  override suspend fun turnedOffNoticeSeen() = onePromptAtATime.withLock {
    if (isTurnedOffNoticeDue.value) state.changeEvenIfNotKept(KeptAppLock.Off)
  }

  fun cameOnScreen() {
    means.read()
    if (timeAway.isOffScreen) {
      when {
        timeAway.isLongEnoughToLock -> state.lock()
        isLocked.value -> lock()
      }
    }
    timeAway.cameOnScreen()
  }

  fun wentOffScreen() {
    timesLeft++
    timeAway.wentOffScreen()
  }

  fun wentBehind() = timeAway.wentBehind()

  fun cameInFront(isInSplitScreen: Boolean) {
    when {
      !isLocked.value -> if (timeAway.isLongEnoughToLock) lock()
      !isInSplitScreen -> lock()
    }
    timeAway.cameInFront()
  }

  fun lock() {
    val isAskingToUnlock = isLocked.value && onePromptAtATime.isLocked
    if (!isAskingToUnlock) state.lock()
  }

  private suspend fun confirmOwner(title: String): PromptAnswer {
    val answer = owner.askForBiometricOrScreenLock(title)
    if (answer == Confirmed) {
      state.open()
      if (timeAway.isRunning) timeAway.startAnew()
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
