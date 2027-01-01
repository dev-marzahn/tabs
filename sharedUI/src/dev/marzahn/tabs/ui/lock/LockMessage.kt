package dev.marzahn.tabs.ui.lock

import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.UnlockEnding
import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.lock_failed_text
import dev.marzahn.tabs.ui.resources.lock_locked_out_text
import dev.marzahn.tabs.ui.resources.lock_no_biometric_set_up_text
import dev.marzahn.tabs.ui.resources.lock_no_usable_biometric_text
import dev.marzahn.tabs.ui.resources.lock_still_title
import dev.marzahn.tabs.ui.resources.lock_title
import dev.marzahn.tabs.ui.resources.lock_try_again
import dev.marzahn.tabs.ui.resources.lock_unlock
import dev.marzahn.tabs.ui.resources.lock_waiting_text
import org.jetbrains.compose.resources.StringResource

internal enum class LockMessage(val title: StringResource, val text: StringResource, val button: StringResource) {
  Waiting(Res.string.lock_title, Res.string.lock_waiting_text, Res.string.lock_unlock),
  Failed(Res.string.lock_still_title, Res.string.lock_failed_text, Res.string.lock_try_again),
  LockedOut(Res.string.lock_still_title, Res.string.lock_locked_out_text, Res.string.lock_unlock),
  NoBiometricSetUp(Res.string.lock_title, Res.string.lock_no_biometric_set_up_text, Res.string.lock_unlock),
  NoUsableBiometric(Res.string.lock_title, Res.string.lock_no_usable_biometric_text, Res.string.lock_unlock),
}

internal enum class PastTries(private val message: LockMessage) {
  NoneFailed(LockMessage.Waiting),
  LastFailed(LockMessage.Failed),
  LockedOut(LockMessage.LockedOut),
  ;

  fun onNewPrompt(): PastTries = if (this == LastFailed) NoneFailed else this

  fun after(ending: UnlockEnding): PastTries = when (ending) {
    PromptAnswer.Confirmed, UnlockEnding.LockTurnedItselfOff -> NoneFailed
    PromptAnswer.Cancelled -> this
    PromptAnswer.LockedOut -> LockedOut
    PromptAnswer.NotRecognised, PromptAnswer.BiometricGone -> if (this == LockedOut) this else LastFailed
  }

  fun messageWith(means: UnlockMeans): LockMessage = when (means) {
    UnlockMeans.NoBiometricSetUp -> LockMessage.NoBiometricSetUp
    UnlockMeans.NoUsableBiometric -> LockMessage.NoUsableBiometric
    UnlockMeans.UsableBiometric, UnlockMeans.NoScreenLock -> message
  }
}
