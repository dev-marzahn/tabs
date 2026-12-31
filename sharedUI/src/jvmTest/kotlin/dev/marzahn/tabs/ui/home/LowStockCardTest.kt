package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.stock.quantity
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TIME_FOR_FOCUS_TO_MOVE_MS = 1_000L

@OptIn(ExperimentalTestApi::class)
class LowStockCardTest {
  private val refillsAskedFor = mutableListOf<Long>()
  private var isScreenReaderOnShowAll = false

  @Test
  fun eachRowReadsAsOneAndItsButtonNamesTheMedication() = showCard("Examplin") {
    onNodeWithText("1 medication is running low").assert(isHeading())
    onNodeWithContentDescription("Examplin 10 mg, enough for 6 days").assertExists()

    onNodeWithContentDescription("Add a refill of Examplin 10 mg").performClick()

    assertEquals(listOf(1L), refillsAskedFor)
  }

  @Test
  fun fourMedicationsAllShow() = showCard("Alphin", "Betin", "Gammin", "Deltin") {
    onNodeWithText("4 medications are running low").assertExists()
    onNodeWithContentDescription("Deltin 10 mg, enough for 6 days").assertExists()
    onNodeWithText("Show all").assertDoesNotExist()
  }

  @Test
  fun showAllRevealsTheRestAndTakesFocusToTheFirstOfThem() = showCard(*FiveNames) {
    onNodeWithContentDescription("Gammin 10 mg, enough for 6 days").assertExists()
    onNodeWithContentDescription("Deltin 10 mg, enough for 6 days").assertDoesNotExist()
    onNodeWithContentDescription("2 more, Deltin 10 mg, Epsilin 10 mg").assertExists()

    onNodeWithText("Show all").performScrollTo().performClick()

    onNodeWithContentDescription("Deltin 10 mg, enough for 6 days").assertIsFocused()
    onNodeWithContentDescription("Epsilin 10 mg, enough for 6 days").assertExists()
    onNodeWithText("Show all").assertDoesNotExist()
  }

  @Test
  fun showAllStaysUntilTheScreenReaderHasFollowedFocus() {
    isScreenReaderOnShowAll = true
    showCard(*FiveNames) {
      onNodeWithText("Show all").performScrollTo()
      mainClock.autoAdvance = false
      onNodeWithText("Show all").performClick()
      mainClock.advanceTimeBy(TIME_FOR_FOCUS_TO_MOVE_MS)
      onNode(hasContentDescription("Deltin 10 mg, enough for 6 days") and isFocused()).assertExists()
      onNodeWithText("Show all").assertExists()

      isScreenReaderOnShowAll = false
      mainClock.autoAdvance = true
      waitForIdle()

      onNodeWithText("Show all").assertDoesNotExist()
    }
  }

  @Test
  fun inLargeTextTheButtonsStartAtTheEdgeOfTheTextAbove() = showCard(*FiveNames, fontScale = 2f) {
    assertEquals(leftOfText("Alphin 10 mg"), onAllNodesWithText("Add a refill", useUnmergedTree = true)[0].left)
    assertEquals(leftOfText("2 more"), leftOfText("Show all"))
  }

  private fun ComposeUiTest.leftOfText(text: String): Dp = onNodeWithText(text, useUnmergedTree = true).left

  private val SemanticsNodeInteraction.left: Dp get() = getUnclippedBoundsInRoot().left

  private fun showCard(vararg names: String, fontScale: Float = 1f, test: ComposeUiTest.() -> Unit) =
    runComposeUiTestOnAPhoneSetTo(Locale.UK) {
      val lowStocks = names.mapIndexed { index, name -> sixDaysOf(name, medicationId = index + 1L) }
      setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
          TabsTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
              LowStockCard(
                rows = lowStockRows(lowStocks, findItemUnderScreenReader = ::showAllUnderScreenReader),
                onAddRefill = { refillsAskedFor += it },
              )
            }
          }
        }
      }
      test()
    }

  private fun showAllUnderScreenReader(): ItemUnderScreenReader? =
    if (isScreenReaderOnShowAll) ItemUnderScreenReader { isScreenReaderOnShowAll } else null

  private fun sixDaysOf(name: String, medicationId: Long) = LowStock(
    medication = Medication(
      id = medicationId,
      name = name,
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
    ),
    reason = LowStockReason.FewDaysLeft(StockLevel.Left(quantity("6")), daysLeft = 6),
  )

  private companion object {
    val FiveNames = arrayOf("Alphin", "Betin", "Gammin", "Deltin", "Epsilin")
  }
}
