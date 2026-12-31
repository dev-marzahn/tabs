package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import dev.marzahn.tabs.ui.navigation.HoldTodayBackWhile
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject

sealed interface AnswerSaves {
  data object None : AnswerSaves

  data class Running(val count: Int, val hasFailure: Boolean) : AnswerSaves

  data object AllSaved : AnswerSaves
}

internal fun AnswerSaves.withOneStarted(): AnswerSaves.Running = when (this) {
  is AnswerSaves.Running -> copy(count = count + 1)
  AnswerSaves.None, AnswerSaves.AllSaved -> AnswerSaves.Running(count = 1, hasFailure = false)
}

internal fun AnswerSaves.withOneEnded(isSaved: Boolean): AnswerSaves {
  check(this is AnswerSaves.Running) { "No answer is being saved" }
  val hasFailureNow = hasFailure || !isSaved
  return when {
    count > 1 -> AnswerSaves.Running(count - 1, hasFailureNow)
    hasFailureNow -> AnswerSaves.None
    else -> AnswerSaves.AllSaved
  }
}

@Composable
internal fun HoldTodayBackUntilSaved(saves: AnswerSaves, onAcknowledgeAllSaved: () -> Unit) {
  val navigator = koinInject<TabsNavigator>()
  HoldTodayBackWhile(saves != AnswerSaves.None)
  SideEffect(saves) {
    if (saves == AnswerSaves.AllSaved) {
      navigator.openTodayIfHeldBack()
      onAcknowledgeAllSaved()
    }
  }
}
