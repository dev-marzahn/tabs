package dev.marzahn.tabs.android.lock

import android.app.KeyguardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationRequest.BodyContent.PlainText
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import dev.marzahn.tabs.android.LatestStarted
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.lock.UnlockMeans
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FAILED_TRIES_BEFORE_LOCKOUT = 5

class SystemOwnerPrompt(context: Context) : OwnerPrompt {
  private val biometrics = BiometricManager.from(context)
  private val keyguard = context.getSystemService(KeyguardManager::class.java)
  private val screens = LatestStarted(onReplaced = PromptScreen::giveUp)
  private var failedTriesSinceConfirmed = 0
  private var isLockedOutByThisPrompt = false
  private val open = MutableStateFlow(false)
  val isOpen = open.asStateFlow()

  fun bindTo(activity: ComponentActivity) {
    screens.follow(activity.lifecycle, PromptScreen(activity, onFailedTry = ::countFailedTry))
  }

  override fun unlockMeans(): UnlockMeans =
    if (keyguard.isDeviceSecure) meansBesideScreenLock() else UnlockMeans.NoScreenLock

  override fun isBiometricPossible(): Boolean = meansBesideScreenLock() != UnlockMeans.NoUsableBiometric

  private fun meansBesideScreenLock(): UnlockMeans =
    when (biometrics.canAuthenticate(Authenticators.BIOMETRIC_WEAK)) {
      BiometricManager.BIOMETRIC_SUCCESS -> UnlockMeans.UsableBiometric
      BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
      BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
      -> UnlockMeans.NoBiometricSetUp
      else -> UnlockMeans.NoUsableBiometric
    }

  override suspend fun askForBiometric(words: TurnOnWords): PromptAnswer {
    val request = biometricRequest(words.title, Fallback.CustomOption(words.cancel)) {
      setContent(PlainText(words.text))
    }
    return answerTo { ask(request) }
  }

  override suspend fun askForBiometricOrScreenLock(title: String): PromptAnswer {
    val request = biometricRequest(title, Fallback.DeviceCredential) { setIsConfirmationRequired(false) }
    val answer = answerTo {
      isLockedOutByThisPrompt = false
      ask(request)
    }
    return when {
      answer == PromptAnswer.Cancelled && isLockedOutByThisPrompt -> PromptAnswer.LockedOut
      answer == PromptAnswer.LockedOut || answer == PromptAnswer.BiometricGone -> askForScreenLock(title) ?: answer
      else -> answer
    }
  }

  private suspend fun askForScreenLock(title: String): PromptAnswer? {
    @Suppress("DEPRECATION")
    val screenLockPage = keyguard.createConfirmDeviceCredentialIntent(title, null) ?: return null
    return answerTo { askOn(screenLockPage) }.takeIf { it == PromptAnswer.Confirmed }
  }

  private suspend fun answerTo(ask: PromptScreen.() -> Deferred<PromptAnswer>): PromptAnswer =
    withContext(Dispatchers.Main.immediate) {
      val screen = screens.current.value ?: return@withContext PromptAnswer.Cancelled
      open.value = true
      try {
        answerTo(screen.ask())
      } finally {
        open.value = false
      }
    }

  private suspend fun answerTo(asked: Deferred<PromptAnswer>): PromptAnswer =
    try {
      asked.await().also { if (it == PromptAnswer.Confirmed) failedTriesSinceConfirmed = 0 }
    } finally {
      if (!asked.isCompleted) closePromptOf(asked)
    }

  private suspend fun closePromptOf(asked: Deferred<PromptAnswer>) = withContext(NonCancellable) {
    val closing = launch { screens.current.collectLatest { it?.closePrompt() } }
    asked.join()
    closing.cancel()
  }

  private fun countFailedTry() {
    failedTriesSinceConfirmed++
    if (failedTriesSinceConfirmed % FAILED_TRIES_BEFORE_LOCKOUT == 0) isLockedOutByThisPrompt = true
  }
}
