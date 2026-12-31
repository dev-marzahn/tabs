package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.time.Duration.Companion.milliseconds

private val LongestLateStep = 20.milliseconds.inWholeNanoseconds
private val LongestSteadyStep = 50.milliseconds.inWholeNanoseconds

internal class SteadyFrameClock(private val frames: MonotonicFrameClock) : MonotonicFrameClock {
  private var lastFrameNanos: Long? = null
  private var lastSteadyStep = 0L
  private var nextStepAllowance = LongestLateStep
  private var nanosNotCounted = 0L

  override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R =
    frames.withFrameNanos { frameNanos ->
      val step = frameNanos - (lastFrameNanos ?: frameNanos)
      nanosNotCounted += (step - nextStepAllowance).coerceAtLeast(0)
      val steadyStep = if (step <= LongestSteadyStep) step else 0
      nextStepAllowance = minOf(steadyStep, lastSteadyStep).coerceAtLeast(LongestLateStep)
      lastSteadyStep = steadyStep
      lastFrameNanos = frameNanos
      onFrame(frameNanos - nanosNotCounted)
    }
}

@Composable
internal fun rememberSteadyFrameClock(): SteadyFrameClock {
  val scope = rememberCoroutineScope()
  return remember(scope) { SteadyFrameClock(checkNotNull(scope.coroutineContext[MonotonicFrameClock])) }
}
