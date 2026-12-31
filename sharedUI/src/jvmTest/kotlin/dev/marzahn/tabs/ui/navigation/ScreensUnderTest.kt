package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

internal const val FRAME_MILLIS = 16L
internal const val SWITCH_MILLIS = 3 * FRAME_MILLIS
internal const val MID_CHANGE_MILLIS = 100L
private const val CHANGE_WITH_ROOM_MILLIS = 1000L

internal val AnimationsOff = object : MotionDurationScale {
  override val scaleFactor = 0f
}

private data class NamedScreen(val name: String) : NavKey

@OptIn(ExperimentalTestApi::class)
internal class ScreensUnderTest(ui: ComposeUiTest) : ComposeUiTest by ui {
  private val backStack = mutableStateListOf<NavKey>(NamedScreen("First"))
  private val navigator = TabsNavigator().apply { attach(backStack) }
  val backSwipe = BackSwipe()
  val openScreens get() = backStack.map { (it as NamedScreen).name }

  @Composable
  fun Show() {
    backSwipe.Provide {
      TabsTheme {
        ScreensOf(
          navigator,
          rememberDecoratedNavEntries(
            backStack,
            entryProvider = entryProvider {
              entry<NamedScreen> { (name) ->
                Page(name, onUpperHalf = { open("$name+") }, onLowerHalf = ::goBack)
              }
            },
          ),
        )
      }
    }
  }

  fun goBack() = navigator.pop()

  fun open(name: String) {
    backStack += NamedScreen(name)
  }

  fun openWithoutWatching(name: String) {
    open(name)
    advanceToTheEnd()
  }
}

@OptIn(ExperimentalTestApi::class)
internal fun runWithScreens(
  effectContext: CoroutineContext = EmptyCoroutineContext,
  test: ScreensUnderTest.() -> Unit,
) = runComposeUiTest(ComposeUiTestConfig(effectContext = effectContext)) {
  mainClock.autoAdvance = false
  val screens = ScreensUnderTest(this)
  setContent { screens.Show() }
  advanceToTheEnd()
  screens.test()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.advance(millis: Long) {
  waitForIdle()
  mainClock.advanceTimeBy(millis)
  waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.advanceToTheEnd() = advance(CHANGE_WITH_ROOM_MILLIS)
