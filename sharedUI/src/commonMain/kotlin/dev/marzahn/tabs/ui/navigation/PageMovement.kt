package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Stable
internal class PageMovement {
  var isUnderway by mutableStateOf(false)
    private set

  @Composable
  fun Follow(page: AnimatedVisibilityScope) {
    if (page.transition.targetState != EnterExitState.Visible) return
    val hasArrived = page.transition.currentState == EnterExitState.Visible
    SideEffect { isUnderway = !hasArrived }
  }
}
