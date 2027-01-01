package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.navigation.HeldBackToday
import dev.marzahn.tabs.ui.navigation.HoldTodayBackWhile
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.openTodayIfHeldBack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import org.koin.compose.koinInject

internal sealed interface SaveProgress {
  data object None : SaveProgress

  data class Running(val count: Int, val hasFailure: Boolean, val isLeaving: Boolean) : SaveProgress

  data class AllSaved(val isLeaving: Boolean) : SaveProgress
}

internal enum class LeavingAnswer { Now, OnceSaved }

internal class AnswerSaves {
  private val _progress = MutableStateFlow<SaveProgress>(SaveProgress.None)
  val progress: StateFlow<SaveProgress> = _progress.asStateFlow()

  fun start() = _progress.update { current ->
    when (current) {
      SaveProgress.None -> SaveProgress.Running(count = 1, hasFailure = false, isLeaving = false)
      is SaveProgress.Running -> current.copy(count = current.count + 1)
      is SaveProgress.AllSaved -> SaveProgress.Running(count = 1, hasFailure = false, current.isLeaving)
    }
  }

  fun end(isSaved: Boolean) = _progress.update { current ->
    check(current is SaveProgress.Running) { "No answer is being saved" }
    val hasFailure = current.hasFailure || !isSaved
    when {
      current.count > 1 -> current.copy(count = current.count - 1, hasFailure = hasFailure)
      hasFailure -> SaveProgress.None
      else -> SaveProgress.AllSaved(current.isLeaving)
    }
  }

  fun requestLeaving(): LeavingAnswer {
    val progress = _progress.updateAndGet { current ->
      when (current) {
        SaveProgress.None -> current
        is SaveProgress.Running -> current.copy(isLeaving = true)
        is SaveProgress.AllSaved -> current.copy(isLeaving = true)
      }
    }
    return if (progress == SaveProgress.None) LeavingAnswer.Now else LeavingAnswer.OnceSaved
  }

  fun acknowledge(allSaved: SaveProgress.AllSaved): Boolean = _progress.compareAndSet(allSaved, SaveProgress.None)
}

@Composable
internal fun LeavingOnceSaved(saves: AnswerSaves, interceptsSystemBack: Boolean, leave: () -> Unit) {
  val navigator = koinInject<TabsNavigator>()
  val progress by saves.progress.collectAsStateWithLifecycle()
  val isSaving = progress != SaveProgress.None
  HoldTodayBackWhile(isSaving)
  SystemBackHandler(isEnabled = interceptsSystemBack || isSaving, onBack = leave)
  SideEffect(progress) {
    val allSaved = progress as? SaveProgress.AllSaved
    if (allSaved != null && saves.acknowledge(allSaved)) {
      val heldBack = navigator.openTodayIfHeldBack()
      if (heldBack == HeldBackToday.None && allSaved.isLeaving) leave()
    }
  }
}
