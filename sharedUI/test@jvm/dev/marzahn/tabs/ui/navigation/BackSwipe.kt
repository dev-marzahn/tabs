package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

@OptIn(ExperimentalTestApi::class)
internal class BackSwipe {
  private val finger = DirectNavigationEventInput()
  private val owner = object : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(finger) }
  }

  @Composable
  fun Provide(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner, content)

  context(ui: ComposeUiTest)
  fun halfway() {
    ui.runOnIdle { finger.backStarted(NavigationEvent()) }
    ui.advance(FRAME_MILLIS)
    ui.runOnIdle { finger.backProgressed(NavigationEvent(progress = 0.5f)) }
    ui.advance(4 * FRAME_MILLIS)
  }

  context(ui: ComposeUiTest)
  fun finish() = ui.runOnIdle { finger.backCompleted() }

  context(ui: ComposeUiTest)
  fun takeBack() = ui.runOnIdle { finger.backCancelled() }

  context(ui: ComposeUiTest)
  fun allTheWay() {
    halfway()
    finish()
    ui.advanceToTheEnd()
  }
}
