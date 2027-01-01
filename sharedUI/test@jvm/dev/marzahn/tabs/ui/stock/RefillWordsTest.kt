package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.time.Instant

private val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
private val addedAt = Instant.parse("2026-12-19T11:15:00Z")
private val shownAddedAt = LocalDateTime(2026, 12, 19, 11, 15)
private val added = AddedRefill(Refill(id = 1, quantity = Amount.parse("28"), addedAt = addedAt), shownAddedAt)

@OptIn(ExperimentalTestApi::class)
class RefillWordsTest {
  @Test
  fun stockLeftGoesUpByTheRefill() = assertFacts(
    before = left("5"),
    refill = "28",
    "Stock now, 5 tablets left",
    "After this refill, 33 tablets left",
  )

  @Test
  fun anExcessComesOffTheRefill() = assertFacts(
    before = beyond("1"),
    refill = "28",
    "Stock now, none left, 1 tablet more taken than counted",
    "After this refill, 27 tablets left, 28 tablets, less the 1 tablet more taken than counted",
  )

  @Test
  fun aRefillEqualToTheExcessLeavesNone() = assertFacts(
    before = beyond("28"),
    refill = "28",
    "Stock now, none left, 28 tablets more taken than counted",
    "After this refill, none left, 28 tablets, less the 28 tablets more taken than counted",
  )

  @Test
  fun aRefillSmallerThanTheExcessSaysWhatIsStillBeyond() = assertFacts(
    before = beyond("30"),
    refill = "28",
    "Stock now, none left, 30 tablets more taken than counted",
    "After this refill, none left, 28 tablets, less 28 of the 30 tablets more taken than counted. " +
      "That leaves 2 tablets more taken than counted.",
  )

  @Test
  fun aRefillIsReadWithItsDateAndItsButtonNamesTheQuantity() = onAnEnglishPhone {
    setContent {
      TabsTheme { StockRefills(contentWithTheRefill(left("33")), onRemove = {}) }
    }

    onNodeWithContentDescription("28 tablets, added 19 December 2026 at 11:15").assertExists()
    onNodeWithContentDescription("Remove the refill of 28 tablets").assertHasClickAction()
  }

  @Test
  fun removingSaysWhatStockBecomes() = assertRemovals(
    left("33") to "28 tablets, added 19 Dec 2026, 11:15. Stock goes from 33 tablets to 5 tablets. Your intakes stay.",
    left("28") to "28 tablets, added 19 Dec 2026, 11:15. That leaves none. Your intakes stay.",
    left("5") to "28 tablets, added 19 Dec 2026, 11:15. " +
      "That leaves none, with 23 tablets more taken than counted. Your intakes stay.",
  )

  private fun assertFacts(before: StockLevel, refill: String, vararg spoken: String) = onAnEnglishPhone {
    val content = AddRefillContent(stock(before), packSizes = emptyList(), picked = null)
    val form = StockFormUiState.Form(examplin, content, TypedQuantity(refill))
    setContent {
      TabsTheme { RefillFacts(examplin.unit, before, form.afterRefill) }
    }
    spoken.forEach { onNodeWithContentDescription(it).assertExists() }
  }

  private fun assertRemovals(vararg questionByLevel: Pair<StockLevel, String>) = onAnEnglishPhone {
    setContent {
      TabsTheme {
        Column {
          questionByLevel.forEach { (level) -> Text(formatRefillRemoval(added, contentWithTheRefill(level))) }
        }
      }
    }
    questionByLevel.forEach { (_, question) -> onNodeWithText(question).assertExists() }
  }

  private fun onAnEnglishPhone(test: suspend ComposeUiTest.() -> Unit) = runComposeUiTestOnAPhoneSetTo(Locale.UK, test)
}

private fun left(quantity: String) = StockLevel.Left(quantity(quantity))

private fun beyond(quantity: String) = StockLevel.TakenBeyondCount(quantity(quantity))

private fun stock(level: StockLevel) =
  Stock(level, quantity("10"), addedAt, refillsNewestFirst = emptyList(), LowStockSettings())

private fun contentWithTheRefill(level: StockLevel) =
  StockUiState.Content(examplin, stock(level), shownAddedAt, listOf(added), lowReason = null)
