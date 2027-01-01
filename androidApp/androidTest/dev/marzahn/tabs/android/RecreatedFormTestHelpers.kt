package dev.marzahn.tabs.android

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import org.koin.core.context.GlobalContext

internal fun ComposeTestRule.openTodayByTouch(test: (ActivityScenario<MainActivity>) -> Unit) = withOnScreenKeyboard {
  GlobalContext.get().get<FirstRunStorage>().markCompleted()
  InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
  ActivityScenario.launch(MainActivity::class.java).use { activity ->
    awaitWindowFocus(activity, hasFocus = true)
    test(activity)
  }
}

internal fun ComposeTestRule.typeAndCloseKeyboard(
  activity: ActivityScenario<MainActivity>,
  field: SemanticsMatcher,
  text: String,
) {
  openKeyboardIn(activity, field)
  onNode(field).performTextReplacement(text)
  closeKeyboard(activity)
  awaitNode(field and isFocused())
}

internal fun ComposeTestRule.openKeyboardIn(activity: ActivityScenario<MainActivity>, field: SemanticsMatcher) {
  awaitNode(field).performScrollTo().performClick()
  awaitKeyboard(activity, isOpen = true)
}

internal fun ComposeTestRule.closeKeyboard(activity: ActivityScenario<MainActivity>) {
  activity.onActivity {
    WindowCompat.getInsetsController(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.ime())
  }
  awaitKeyboard(activity, isOpen = false)
}

internal fun ComposeTestRule.assertShownWithNoFieldFocusedAndNoKeyboard(
  activity: ActivityScenario<MainActivity>,
  field: SemanticsMatcher,
) {
  awaitNode(field)
  awaitWindowFocus(activity, hasFocus = true)
  UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).waitForIdle()
  onNode(hasSetTextAction() and isFocused()).assertDoesNotExist()
  awaitKeyboard(activity, isOpen = false)
}
