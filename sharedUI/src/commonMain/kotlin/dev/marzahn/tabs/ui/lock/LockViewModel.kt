package dev.marzahn.tabs.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.logic.lock.AppLock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class LockViewModel(private val lock: AppLock) : ViewModel() {
  private val pastTries = MutableStateFlow(PastTries.NoneFailed)
  private val onePromptAtATime = Mutex()
  private val messagesOfClosedPrompts = Channel<LockMessage>(Channel.CONFLATED)
  private var lastBackStack: List<NavKey>? = null

  val message = combine(lock.unlockMeans, pastTries) { means, tries -> tries.messageWith(means) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, currentMessage())
  val closedPrompts = messagesOfClosedPrompts.receiveAsFlow().filterNot { lock.isAskDue.value }

  suspend fun askWhenDue(backStacks: Flow<List<NavKey>>, promptTitle: String) =
    combine(lock.isAskDue, backStacks, ::Pair).collect { (isAskDue, backStack) ->
      val isScreenOpened = lastBackStack?.let(backStack::hasScreenOpenedSince) ?: true
      lastBackStack = backStack
      if (isAskDue || isScreenOpened) ask(promptTitle)
    }

  fun askAgain(promptTitle: String) {
    if (!onePromptAtATime.isLocked) ask(promptTitle)
  }

  private fun ask(promptTitle: String) {
    viewModelScope.launch {
      onePromptAtATime.withLock {
        messagesOfClosedPrompts.tryReceive()
        pastTries.update(PastTries::onNewPrompt)
        val ending = lock.unlock(promptTitle)
        pastTries.update { it.after(ending) }
        if (lock.isLocked.value) messagesOfClosedPrompts.send(currentMessage())
      }
    }
  }

  private fun currentMessage() = pastTries.value.messageWith(lock.unlockMeans.value)
}

private fun List<NavKey>.hasScreenOpenedSince(earlier: List<NavKey>): Boolean {
  val screensOverFirst = drop(1)
  return screensOverFirst != earlier.drop(1).take(screensOverFirst.size)
}
