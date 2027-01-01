package dev.marzahn.tabs.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class PickerFieldTest {
  @Test
  fun aTapEnterAndTheSpaceBarEachOpenThePickerOnce() = runComposeUiTest {
    var timesOpened = 0
    lateinit var input: InputModeManager
    setContent {
      input = LocalInputModeManager.current
      TabsTheme {
        PickerField("Time", "08:00", Res.drawable.ic_home_clock, isError = false, onClick = { timesOpened++ })
      }
    }
    val field = onNodeWithText("Time")

    field.performClick()
    assertEquals(1, timesOpened)
    field.assertIsNotFocused()

    runOnIdle { input.requestInputMode(InputMode.Keyboard) }
    field.requestFocus().assertIsFocused().performKeyInput { pressKey(Key.Enter) }
    assertEquals(2, timesOpened)

    field.performKeyInput { pressKey(Key.Spacebar) }
    assertEquals(3, timesOpened)
  }

  @Test
  fun theFocusedFieldHasABorderInThePrimaryColour() = runComposeUiTest {
    lateinit var input: InputModeManager
    var primary = Color.Unspecified
    setContent {
      input = LocalInputModeManager.current
      TabsTheme {
        primary = MaterialTheme.colorScheme.primary
        PickerField("Time", "08:00", Res.drawable.ic_home_clock, isError = false, onClick = {})
      }
    }
    val field = onNodeWithText("Time")
    assertNotEquals(primary, field.borderColour())

    runOnIdle { input.requestInputMode(InputMode.Keyboard) }
    field.requestFocus()

    assertEquals(primary, field.borderColour())
  }

  private fun SemanticsNodeInteraction.borderColour(): Color {
    val pixels = captureToImage().toPixelMap()
    return pixels[0, pixels.height / 2]
  }
}
