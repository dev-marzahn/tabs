package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.lifecycle.Lifecycle
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MovingScreensLifecycleTest {
  @Test
  fun aScreenIsResumedOnceItHasArrived() = runWithScreens {
    open("Second")
    advance(MID_CHANGE_MILLIS)
    assertEquals(Lifecycle.State.STARTED, lifecycleOf("Second"))

    advanceToTheEnd()
    assertEquals(Lifecycle.State.RESUMED, lifecycleOf("Second"))
  }

  @Test
  fun aScreenThatHasLeftTheStackIsOnlyCreatedWhileItMovesAway() = runWithScreens {
    openWithoutWatching("Second")

    goBack()
    advance(MID_CHANGE_MILLIS)

    assertEquals(Lifecycle.State.CREATED, lifecycleOf("Second"))
    assertEquals(Lifecycle.State.STARTED, lifecycleOf("First"))
  }
}
