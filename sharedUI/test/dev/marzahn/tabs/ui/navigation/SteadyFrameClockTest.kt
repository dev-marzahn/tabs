package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SteadyFrameClockTest {
  @Test
  fun aPhoneThatDrawsSlowlyButSteadilyKeepsTheMotionsPace() = runTest(UnconfinedTestDispatcher()) {
    val frames = BroadcastFrameClock()
    var progress = 0f
    val motion = launch(SteadyFrameClock(frames)) {
      animate(0f, 1f, animationSpec = tween(durationMillis = 330, easing = LinearEasing)) { value, _ ->
        progress = value
      }
    }

    repeat(11) { frame -> frames.sendFrame((frame * 33).milliseconds.inWholeNanoseconds) }

    assertTrue(progress > 0.9f, "The motion had only come to $progress")
    motion.cancel()
  }
}
