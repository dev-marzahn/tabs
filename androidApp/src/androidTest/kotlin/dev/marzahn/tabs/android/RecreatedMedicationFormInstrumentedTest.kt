package dev.marzahn.tabs.android

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import dev.marzahn.tabs.android.medications.openFormForExamplin
import dev.marzahn.tabs.android.medications.openStoredExamplin
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_unit_label
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class RecreatedMedicationFormInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val koin = GlobalContext.get()
  private val unit = hasSetTextAction() and hasText(text(Res.string.add_medication_unit_label))

  @Before
  fun openOnTodayByTouch() {
    koin.get<FirstRunStorage>().markCompleted()
    instrumentation.setInTouchMode(true)
  }

  @Test
  fun editMedicationKeepsWhatWasTypedAndOpensNoKeyboard() = openTabs { activity ->
    openStoredExamplin(activity)
    typeUnitAndCloseKeyboard(activity)

    activity.recreate()

    assertShownWithNoFieldFocusedAndNoKeyboard(activity, unit and hasText("sachet"))
  }

  @Test
  fun addMedicationKeepsWhatWasTypedAndOpensNoKeyboard() = openTabs { activity ->
    compose.openFormForExamplin(activity)
    typeUnitAndCloseKeyboard(activity)

    activity.recreate()

    assertShownWithNoFieldFocusedAndNoKeyboard(activity, unit and hasText("sachet"))
  }

  @Test
  fun theSearchOpensTheKeyboardOnOpeningButNotAgainOnceItWasClosed() = openTabs { activity ->
    activity.onActivity { koin.get<TabsNavigator>().navigate(AddMedication) }
    compose.awaitNode(hasSetTextAction() and isFocused())
    compose.awaitKeyboard(activity, isOpen = true)
    compose.onNode(hasSetTextAction()).performTextReplacement("Examplin")
    closeKeyboard(activity)

    activity.recreate()

    assertShownWithNoFieldFocusedAndNoKeyboard(activity, hasSetTextAction() and hasText("Examplin"))
  }

  private fun openTabs(test: (ActivityScenario<MainActivity>) -> Unit) = withOnScreenKeyboard {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      compose.awaitWindowFocus(activity, hasFocus = true)
      test(activity)
    }
  }

  private fun typeUnitAndCloseKeyboard(activity: ActivityScenario<MainActivity>) {
    compose.awaitNode(unit).performScrollTo().performClick()
    compose.awaitKeyboard(activity, isOpen = true)
    compose.onNode(unit).performTextReplacement("sachet")
    closeKeyboard(activity)
    compose.awaitNode(unit and isFocused())
  }

  private fun closeKeyboard(activity: ActivityScenario<MainActivity>) {
    Espresso.closeSoftKeyboard()
    compose.awaitKeyboard(activity, isOpen = false)
  }

  private fun assertShownWithNoFieldFocusedAndNoKeyboard(
    activity: ActivityScenario<MainActivity>,
    field: SemanticsMatcher,
  ) {
    compose.awaitNode(field)
    compose.awaitWindowFocus(activity, hasFocus = true)
    UiDevice.getInstance(instrumentation).waitForIdle()
    compose.onNode(hasSetTextAction() and isFocused()).assertDoesNotExist()
    compose.awaitKeyboard(activity, isOpen = false)
  }
}
