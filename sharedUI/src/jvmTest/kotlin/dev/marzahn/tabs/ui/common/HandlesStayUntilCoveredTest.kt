package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class HandlesStayUntilCoveredTest {
  @Test
  fun fieldsKeepTheirHandlesForTheFramesTheCoverNeedsAndGetThemBackAtOnce() = runComposeUiTest {
    val window = FakeWindow()
    var areHandlesShown = false
    setContent {
      CompositionLocalProvider(LocalWindowInfo provides window) {
        HandlesStayUntilCovered { areHandlesShown = LocalWindowInfo.current.isWindowFocused }
      }
    }
    waitForIdle()
    mainClock.autoAdvance = false

    runOnIdle { window.isWindowFocused = false }
    repeat(2) { mainClock.advanceTimeByFrame() }
    assertTrue(areHandlesShown)
    mainClock.advanceTimeBy(100)
    assertFalse(areHandlesShown)

    runOnIdle { window.isWindowFocused = true }
    repeat(2) { mainClock.advanceTimeByFrame() }
    assertTrue(areHandlesShown)
  }
}

private class FakeWindow : WindowInfo {
  override var isWindowFocused by mutableStateOf(true)
}
