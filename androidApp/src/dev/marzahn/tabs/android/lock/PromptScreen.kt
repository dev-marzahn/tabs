package dev.marzahn.tabs.android.lock

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.AuthenticationResultCallback
import androidx.biometric.BiometricPrompt
import androidx.biometric.registerForAuthenticationResult
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.repeatOnLifecycle
import dev.marzahn.tabs.logic.lock.PromptAnswer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val timeForAPromptToClose = 1.seconds

internal class PromptScreen(private val activity: ComponentActivity, onFailedTry: () -> Unit) {
  private val asker: Asker by activity.viewModels()

  private val biometric = activity.registerForAuthenticationResult(
    object : AuthenticationResultCallback {
      override fun onAuthResult(result: AuthenticationResult) = asker.answer(result.toAnswer())

      override fun onAuthAttemptFailed() = onFailedTry()
    },
  )

  private val screenLock = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    asker.answer(if (it.resultCode == Activity.RESULT_OK) PromptAnswer.Confirmed else PromptAnswer.Cancelled)
  }

  fun ask(request: AuthenticationRequest): CompletableDeferred<PromptAnswer> =
    asker.newAsk().also { biometric.launch(request) }

  fun askOn(screenLockPage: Intent): CompletableDeferred<PromptAnswer> =
    asker.newAsk().also { screenLock.launch(screenLockPage) }

  fun giveUp() = asker.answer(PromptAnswer.Cancelled)

  suspend fun closePrompt() = asker.giveUpOnceInFront(activity.lifecycle, closePrompt = biometric::cancel)
}

internal class Asker : ViewModel() {
  private var lastAsk = CompletableDeferred<PromptAnswer>()

  fun newAsk() = CompletableDeferred<PromptAnswer>().also { lastAsk = it }

  fun answer(answer: PromptAnswer) {
    lastAsk.complete(answer)
  }

  suspend fun giveUpOnceInFront(tabs: Lifecycle, closePrompt: () -> Unit) =
    tabs.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      closePrompt()
      delay(timeForAPromptToClose)
      answer(PromptAnswer.Cancelled)
    }

  override fun onCleared() = answer(PromptAnswer.Cancelled)
}

private fun AuthenticationResult.toAnswer(): PromptAnswer = when (this) {
  is AuthenticationResult.Success -> PromptAnswer.Confirmed
  is AuthenticationResult.CustomFallbackSelected -> PromptAnswer.Cancelled
  is AuthenticationResult.Error -> when (errorCode) {
    BiometricPrompt.ERROR_CANCELED,
    BiometricPrompt.ERROR_USER_CANCELED,
    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
    -> PromptAnswer.Cancelled
    BiometricPrompt.ERROR_TIMEOUT,
    BiometricPrompt.ERROR_UNABLE_TO_PROCESS,
    -> PromptAnswer.NotRecognised
    BiometricPrompt.ERROR_LOCKOUT,
    BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
    -> PromptAnswer.LockedOut
    else -> PromptAnswer.BiometricGone
  }
}
