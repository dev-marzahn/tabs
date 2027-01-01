package dev.marzahn.tabs.android.stock

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.assertShownWithNoFieldFocusedAndNoKeyboard
import dev.marzahn.tabs.android.awaitKeyboard
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.closeKeyboard
import dev.marzahn.tabs.android.medications.openStoredExamplin
import dev.marzahn.tabs.android.openTodayByTouch
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_count_label_spoken
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecreatedStockFormInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  @Test
  fun settingStockOpensTheKeyboardOnOpeningButNotAgainOnceItWasClosed() = compose.openTodayByTouch { activity ->
    val count = hasSetTextAction() and hasContentDescription(text(Res.string.stock_count_label_spoken, "tablets"))
    openStoredExamplin(activity) { StockCount(it, replacesCount = false) }
    compose.awaitNode(count and isFocused())
    compose.awaitKeyboard(activity, isOpen = true)
    compose.onNode(count).performTextReplacement("10")
    compose.closeKeyboard(activity)

    activity.recreate()

    compose.assertShownWithNoFieldFocusedAndNoKeyboard(activity, count and hasText("10"))
  }
}
