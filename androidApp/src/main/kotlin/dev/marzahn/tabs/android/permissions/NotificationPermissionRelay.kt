package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import dev.marzahn.tabs.android.LatestStarted
import kotlinx.coroutines.CompletableDeferred

class NotificationPermissionRelay {
  private val screens = LatestStarted<suspend () -> Boolean>()

  fun bindTo(lifecycle: Lifecycle, askOnScreen: suspend () -> Boolean) = screens.follow(lifecycle, askOnScreen)

  suspend fun ask(): Boolean? = screens.current.value?.invoke()
}

internal class NotificationQuestion : ViewModel() {
  private var latestAnswer = CompletableDeferred(false)

  suspend fun ask(showPrompt: () -> Unit): Boolean {
    if (latestAnswer.isCompleted) {
      latestAnswer = CompletableDeferred()
      showPrompt()
    }
    return latestAnswer.await()
  }

  fun answer(granted: Boolean) {
    latestAnswer.complete(granted)
  }

  override fun onCleared() = latestAnswer.cancel()
}
