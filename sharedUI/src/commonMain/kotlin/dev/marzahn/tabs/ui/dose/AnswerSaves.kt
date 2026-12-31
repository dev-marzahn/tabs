package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.navigation.HoldTodayBackWhile
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.openTodayIfHeldBack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.koinInject

internal sealed interface SaveProgress {
  data object None : SaveProgress

  data class Running(val count: Int, val hasFailure: Boolean) : SaveProgress

  data object AllSaved : SaveProgress
}

internal class AnswerSaves {
  private val _progress = MutableStateFlow<SaveProgress>(SaveProgress.None)
  val progress: StateFlow<SaveProgress> = _progress.asStateFlow()

  fun start() = _progress.update { current ->
    when (current) {
      is SaveProgress.Running -> current.copy(count = current.count + 1)
      SaveProgress.None, SaveProgress.AllSaved -> SaveProgress.Running(count = 1, hasFailure = false)
    }
  }

  fun end(isSaved: Boolean) = _progress.update { current ->
    check(current is SaveProgress.Running) { "No answer is being saved" }
    val hasFailure = current.hasFailure || !isSaved
    when {
      current.count > 1 -> SaveProgress.Running(current.count - 1, hasFailure)
      hasFailure -> SaveProgress.None
      else -> SaveProgress.AllSaved
    }
  }

  fun acknowledgeAllSaved() {
    _progress.compareAndSet(SaveProgress.AllSaved, SaveProgress.None)
  }
}

@Composable
internal fun HoldTodayBackUntilSaved(saves: AnswerSaves) {
  val navigator = koinInject<TabsNavigator>()
  val progress by saves.progress.collectAsStateWithLifecycle()
  HoldTodayBackWhile(progress != SaveProgress.None)
  SideEffect(progress) {
    if (progress == SaveProgress.AllSaved) {
      navigator.openTodayIfHeldBack()
      saves.acknowledgeAllSaved()
    }
  }
}
