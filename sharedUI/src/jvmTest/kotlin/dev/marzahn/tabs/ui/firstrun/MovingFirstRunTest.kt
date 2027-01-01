package dev.marzahn.tabs.ui.firstrun

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.ViewModelStore
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertClose
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WELCOME = "Your medication, on your phone."
private const val NOTIFICATIONS =
  "Tabs shows a reminder when a dose is due. Without notifications, reminders can't show."
private const val DENIED = "Notifications are off"
private const val LATER_TAP_MILLIS = 400L

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class MovingFirstRunTest {
  private val permissions = FakeReminderPermissions(bothRequiredAndDenied())
  private val viewModel = ViewModelStore().openFirstRun(permissions)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aLaterPageComesFromTheEndAndAnEarlierOneFromTheStart() = runFirstRun {
    val textAtRest = boundsOf(WELCOME).left

    tap(centerOfButton("Get started"))
    advance(MID_CHANGE_MILLIS)
    assertTrue(boundsOf(NOTIFICATIONS).left > textAtRest)
    advanceToTheEnd()
    assertClose(textAtRest, boundsOf(NOTIFICATIONS).left)

    viewModel.onBack()
    advance(MID_CHANGE_MILLIS)
    assertTrue(boundsOf(WELCOME).left < textAtRest)
    advanceToTheEnd()
    assertClose(textAtRest, boundsOf(WELCOME).left)
    onNodeWithText("Not now").assertDoesNotExist()
  }

  @Test
  fun aTapWhileAPageMovesAsksForNothing() = runFirstRun {
    viewModel.onPrimaryAction()
    advance(MID_CHANGE_MILLIS)

    tap(centerOfButton("Allow notifications"))
    advanceToTheEnd()
    assertEquals(0, permissions.requestNotificationsCalls)

    tap(centerOfButton("Allow notifications"), millisSinceLastTap = LATER_TAP_MILLIS)
    assertEquals(1, permissions.requestNotificationsCalls)
  }

  @Test
  fun aDoubleTapOnNotNowDoesNotOpenTheSettings() = runFirstRun {
    viewModel.onPrimaryAction()
    advanceToTheEnd()

    val notNow = centerOfButton("Not now")
    tap(notNow)
    advance(MID_CHANGE_MILLIS)
    tap(notNow, millisSinceLastTap = MID_CHANGE_MILLIS)
    advanceToTheEnd()

    onNodeWithText(DENIED).assertExists()
    assertEquals(0, permissions.openNotificationSettingsCalls)
  }

  @Test
  fun withAnimationsOffPagesAndTheNoteAreThereAtOnceAndADoubleTapAnswersNothing() = runFirstRun(AnimationsOff) {
    val textAtRest = boundsOf(WELCOME).left

    val getStarted = centerOfButton("Get started")
    tap(getStarted)
    advance(SWITCH_MILLIS)
    onNodeWithText(WELCOME).assertDoesNotExist()
    assertClose(textAtRest, boundsOf(NOTIFICATIONS).left)
    tap(getStarted, millisSinceLastTap = MID_CHANGE_MILLIS)
    advance(SWITCH_MILLIS)
    onNodeWithText(DENIED).assertDoesNotExist()
    assertEquals(0, permissions.requestNotificationsCalls)

    viewModel.onSecondaryAction()
    advance(SWITCH_MILLIS)
    val note = boundsOf(DENIED)
    advanceToTheEnd()
    assertEquals(boundsOf(DENIED), note)
  }

  private fun runFirstRun(
    effectContext: CoroutineContext = EmptyCoroutineContext,
    test: ComposeUiTest.() -> Unit,
  ) = runComposeUiTest(ComposeUiTestConfig(effectContext = effectContext)) {
    mainClock.autoAdvance = false
    setContent { TabsTheme { FirstRunScreen(onComplete = {}, viewModel = viewModel) } }
    advanceToTheEnd()
    test()
  }

  private fun ComposeUiTest.boundsOf(text: String): Rect = onNodeWithText(text).fetchSemanticsNode().boundsInRoot

  private fun ComposeUiTest.centerOfButton(label: String): Offset =
    onNode(hasText(label) and hasClickAction()).fetchSemanticsNode().boundsInRoot.center

  private fun ComposeUiTest.tap(position: Offset, millisSinceLastTap: Long = 0) {
    onRoot().performTouchInput {
      advanceEventTime(millisSinceLastTap)
      click(position)
    }
    waitForIdle()
  }
}
