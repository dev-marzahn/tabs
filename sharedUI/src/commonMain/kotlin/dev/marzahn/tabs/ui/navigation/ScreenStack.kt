package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.nanoseconds

internal class ScreenStack(
  private val keys: List<Any>,
  val isGoingBack: Boolean = false,
  val frontZIndex: Float = 0f,
) {
  val front = keys.last()
  val behind = keys.getOrNull(keys.lastIndex - 1)

  fun changedTo(newKeys: List<Any>): ScreenStack = when {
    newKeys == keys -> this
    keys.take(newKeys.size) == newKeys -> ScreenStack(newKeys, isGoingBack = true, frontZIndex - 1)
    else -> ScreenStack(newKeys, isGoingBack = false, frontZIndex + 1)
  }
}

@Composable
internal fun rememberScreenStack(keys: List<Any>): ScreenStack {
  val latest = remember { LatestStack(ScreenStack(keys)) }
  return remember(keys) { latest.changeTo(keys) }
}

private class LatestStack(private var stack: ScreenStack) {
  fun changeTo(keys: List<Any>): ScreenStack = stack.changedTo(keys).also { stack = it }
}

@Stable
internal class ScreenChange(front: Any) {
  private val shown = SeekableTransitionState(front)
  val isUnderway get() = shown.currentState != shown.targetState

  @Composable
  fun screenInFrontOnTheWayTo(front: Any): Any {
    val isMotionOn = rememberScreenMotion().isOn
    val inFront by remember(front, isMotionOn) {
      derivedStateOf {
        val isMovingIn = isMotionOn && shown.targetState == front && shown.fraction > 0f
        if (isMovingIn) front else shown.currentState
      }
    }
    return inFront
  }

  @Composable
  fun rememberTransitionTo(stack: ScreenStack, swipeProgress: Float?): Transition<Any> {
    val isMotionOn = rememberScreenMotion().isOn
    val transition = rememberTransition(shown, label = "screen")
    val clock = rememberSteadyFrameClock()
    if (swipeProgress != null && stack.behind != null) {
      LaunchedEffect(stack.behind, swipeProgress) {
        withContext(clock) { shown.seekTo(swipeProgress, stack.behind) }
      }
    } else {
      LaunchedEffect(stack.front) {
        withContext(clock) {
          when {
            !isMotionOn -> shown.snapTo(stack.front)
            shown.currentState == stack.front -> shown.returnFromSwipe(transition)
            else -> shown.animateTo(stack.front)
          }
        }
      }
    }
    return transition
  }
}

private suspend fun SeekableTransitionState<Any>.returnFromSwipe(transition: Transition<Any>) {
  if (targetState == currentState) return
  val timeSwiped = transition.totalDurationNanos.nanoseconds * fraction.toDouble()
  coroutineScope {
    animate(fraction, 0f, animationSpec = tween(timeSwiped.inWholeMilliseconds.toInt())) { value, _ ->
      launch { seekTo(value) }
    }
  }
  snapTo(currentState)
}
