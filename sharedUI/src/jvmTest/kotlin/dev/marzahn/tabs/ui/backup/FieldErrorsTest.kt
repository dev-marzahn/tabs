package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.common.ScreenReader
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FieldErrorsTest {
  private var refusals by mutableIntStateOf(0)
  private val steps = mutableListOf<String>()

  @Test
  fun eachRefusalMovesTheScreenReaderToTheFirstFieldBeforeEveryErrorIsSaid() = runComposeUiTest {
    showTwoFieldsWithErrors(isExploringByTouch = true)

    repeat(2) {
      steps.clear()
      refusals++
      waitForIdle()

      onNodeWithText("Password").assertIsFocused()
      assertEquals(listOf("moved", "said Too short. Missing."), steps)
    }
  }

  @Test
  fun withoutAScreenReaderTheFirstFieldStillTakesTheCursor() = runComposeUiTest {
    showTwoFieldsWithErrors(isExploringByTouch = false)

    refusals++
    waitForIdle()

    onNodeWithText("Password").assertIsFocused()
    assertEquals(listOf("said Too short. Missing."), steps)
  }

  private fun ComposeUiTest.showTwoFieldsWithErrors(isExploringByTouch: Boolean) {
    val password = FieldFocus()
    val repeatedPassword = FieldFocus()
    val errors = listOf(FieldError(password, "Too short."), FieldError(repeatedPassword, "Missing."))
    val screenReader = StepRecorder(isExploringByTouch)
    setContent {
      Column {
        BasicText("Password", password.modifier.size(48.dp).focusable())
        BasicText("Repeat password", repeatedPassword.modifier.size(48.dp).focusable())
      }
      FieldErrorsEffect(refusals, if (refusals > 0) errors else emptyList(), screenReader)
    }
  }

  private inner class StepRecorder(override val isExploringByTouch: Boolean) : ScreenReader {
    override fun moveToFocusedItem() {
      steps += "moved"
    }

    override fun announce(text: String) {
      steps += "said $text"
    }
  }
}
