package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Instant

private val nothingChosen = StockFormUiState.Form(
  medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
  content = AddRefillContent(
    stock = Stock(
      level = StockLevel.NoneLeft,
      count = quantity("10"),
      countedAt = Instant.parse("2026-12-14T09:00:00Z"),
      refillsNewestFirst = emptyList(),
      lowStockSettings = LowStockSettings(),
    ),
    packSizes = listOf(Amount.parse("28"), Amount.parse("56")),
    picked = null,
  ),
  typed = TypedQuantity(),
)

@OptIn(ExperimentalTestApi::class)
class RefillChoiceFocusTest {
  @Test
  fun theFocusedSizeIsTintedForAKeyboardButNotForTouch() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val input = SwitchableInput(InputMode.Touch)
    val firstSize = FocusRequester()
    setContent {
      TabsTheme {
        CompositionLocalProvider(LocalInputModeManager provides input) {
          Column { AddRefillFields(nothingChosen, firstSize, onChoose = {}, onTypedChange = {}) }
        }
      }
    }
    runOnIdle { firstSize.requestFocus() }

    onNodeWithText("28 tablets").assertIsFocused()
    assertEquals(backgroundOf("56 tablets"), backgroundOf("28 tablets"))

    input.inputMode = InputMode.Keyboard

    onNodeWithText("28 tablets").assertIsFocused()
    assertNotEquals(backgroundOf("56 tablets"), backgroundOf("28 tablets"))
  }

  private fun ComposeUiTest.backgroundOf(row: String): Color {
    val pixels = onNodeWithText(row).captureToImage().toPixelMap()
    return pixels[pixels.width * 3 / 4, pixels.height / 2]
  }
}

private class SwitchableInput(initial: InputMode) : InputModeManager {
  override var inputMode by mutableStateOf(initial)

  override fun requestInputMode(inputMode: InputMode): Boolean {
    this.inputMode = inputMode
    return true
  }
}
