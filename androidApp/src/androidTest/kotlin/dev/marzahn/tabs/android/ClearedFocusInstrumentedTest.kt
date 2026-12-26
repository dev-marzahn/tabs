package dev.marzahn.tabs.android

import android.view.KeyEvent
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.find_as_typed
import dev.marzahn.tabs.ui.resources.home_action_settings
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class ClearedFocusInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val koin = GlobalContext.get()

  @Before
  fun openOnToday() = koin.get<FirstRunStorage>().markCompleted()

  @After
  fun returnToTouchMode() = instrumentation.setInTouchMode(true)

  @Test
  fun aSearchResultChosenWithTheKeyboardOpenClosesItAndLeavesNoFieldOfTheFormFocused() =
    withOnScreenKeyboard {
      openTodayLastUsed(byTouch = true) { activity ->
        activity.onActivity { koin.get<TabsNavigator>().navigate(AddMedication) }
        compose.click(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextReplacement("Examplin")
        awaitKeyboard(activity, isOpen = true)

        compose.awaitNode(hasText(text(Res.string.find_as_typed, "Examplin"))).performScrollTo().performClick()

        compose.awaitNode(hasText(text(Res.string.add_medication_save)))
        awaitKeyboard(activity, isOpen = false)
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and isFocused()).assertDoesNotExist()
      }
    }

  @Test
  fun anArrowKeyMovesTheFocusToAButtonWhenTabsWasOpenedByTouch() =
    openTodayLastUsed(byTouch = true) { assertAnArrowKeyMovesTheFocusToAButton() }

  @Test
  fun anArrowKeyMovesTheFocusToAButtonWhenTabsWasOpenedByKeyboard() =
    openTodayLastUsed(byTouch = false) { assertAnArrowKeyMovesTheFocusToAButton() }

  private fun openTodayLastUsed(byTouch: Boolean, test: (ActivityScenario<MainActivity>) -> Unit) {
    instrumentation.setInTouchMode(byTouch)
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
      compose.awaitWindowFocus(activity, hasFocus = true)
      test(activity)
    }
  }

  private fun assertAnArrowKeyMovesTheFocusToAButton() {
    instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
    compose.awaitNode(hasClickAction() and isFocused())
  }

  private fun awaitKeyboard(activity: ActivityScenario<MainActivity>, isOpen: Boolean) =
    compose.awaitActivity(activity) {
      val insets = ViewCompat.getRootWindowInsets(it.window.decorView)
      insets?.isVisible(WindowInsetsCompat.Type.ime()) == isOpen
    }
}
