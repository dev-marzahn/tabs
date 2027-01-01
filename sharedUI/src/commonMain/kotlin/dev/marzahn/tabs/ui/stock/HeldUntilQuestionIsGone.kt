package dev.marzahn.tabs.ui.stock

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

internal const val DIALOG_WINDOW_EXIT_MILLIS = 200

@Composable
internal fun heldUntilQuestionIsGone(latest: StockUiState.Content): StockUiState.Content {
  var lastWithQuestion by remember { mutableStateOf<StockUiState.Content?>(null) }
  if (latest.step is StockStep.ConfirmingRemoval) {
    SideEffect { lastWithQuestion = latest }
    return latest
  }
  LaunchedEffect(Unit) {
    if (lastWithQuestion != null) animate(0f, 1f, animationSpec = tween(DIALOG_WINDOW_EXIT_MILLIS)) { _, _ -> }
    lastWithQuestion = null
  }
  return lastWithQuestion
    ?.takeIf { it.refillsNewestFirst != latest.refillsNewestFirst }
    ?.copy(step = StockStep.Changing)
    ?: latest
}
