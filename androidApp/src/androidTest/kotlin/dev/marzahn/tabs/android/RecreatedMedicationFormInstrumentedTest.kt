package dev.marzahn.tabs.android

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.medications.openFormForExamplin
import dev.marzahn.tabs.android.medications.openStoredExamplin
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_unit_label
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class RecreatedMedicationFormInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val unit = hasSetTextAction() and hasText(text(Res.string.add_medication_unit_label))

  @Test
  fun editMedicationKeepsWhatWasTypedAndOpensNoKeyboard() = compose.openTodayByTouch { activity ->
    openStoredExamplin(activity)
    compose.typeAndCloseKeyboard(activity, unit, "sachet")

    activity.recreate()

    compose.assertShownWithNoFieldFocusedAndNoKeyboard(activity, unit and hasText("sachet"))
  }

  @Test
  fun addMedicationKeepsWhatWasTypedAndOpensNoKeyboard() = compose.openTodayByTouch { activity ->
    compose.openFormForExamplin(activity)
    compose.typeAndCloseKeyboard(activity, unit, "sachet")

    activity.recreate()

    compose.assertShownWithNoFieldFocusedAndNoKeyboard(activity, unit and hasText("sachet"))
  }

  @Test
  fun theSearchOpensTheKeyboardOnOpeningButNotAgainOnceItWasClosed() = compose.openTodayByTouch { activity ->
    activity.onActivity { GlobalContext.get().get<TabsNavigator>().navigate(AddMedication) }
    compose.awaitNode(hasSetTextAction() and isFocused())
    compose.awaitKeyboard(activity, isOpen = true)
    compose.onNode(hasSetTextAction()).performTextReplacement("Examplin")
    compose.closeKeyboard(activity)

    activity.recreate()

    compose.assertShownWithNoFieldFocusedAndNoKeyboard(activity, hasSetTextAction() and hasText("Examplin"))
  }
}
