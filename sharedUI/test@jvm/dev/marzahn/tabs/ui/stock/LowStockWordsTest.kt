package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

private val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
private val fourLeft = StockLevel.Left(quantity("4"))
private val noneLeft = LowStockReason.UsedUp(StockLevel.NoneLeft)

@OptIn(ExperimentalTestApi::class)
class LowStockWordsTest {
  @Test
  fun todaySaysTheDaysLeftOrWhatIsLeft() {
    val reasons = listOf(
      fewDaysLeft(6),
      fewDaysLeft(1),
      fewDaysLeft(0),
      underTen(daysLeft = 9),
      underTen(daysLeft = null),
      noneLeft,
    )
    assertWords(
      "Enough for 6 days",
      "Enough for 1 day",
      "Not enough for today",
      "Enough for 9 days",
      "4 tablets left",
      "None left",
    ) { reasons.map { formatWhatIsLeft(LowStock(examplin, it), LowStockWording.Shown) } }
    assertWords(
      "enough for 6 days",
      "enough for 1 day",
      "not enough for today",
      "enough for 9 days",
      "4 tablets left",
      "none left",
    ) { reasons.map { formatWhatIsLeft(LowStock(examplin, it), LowStockWording.Spoken) } }
  }

  @Test
  fun stockSaysWhyItIsLow() {
    val reasons = listOf(
      fewDaysLeft(6),
      fewDaysLeft(0),
      underTen(daysLeft = 9),
      underTen(daysLeft = null),
      noneLeft,
    )
    assertWords(
      "Running low: enough for 6 days.",
      "Running low: not enough for today.",
      "Running low: enough for 9 days, under the 10 tablets you set.",
      "Running low: under the 10 tablets you set.",
      "Running low",
    ) { reasons.map { formatRunningLow(it, examplin.unit, LowStockWording.Shown) } }
    assertWords(
      "running low, enough for 6 days",
      "running low, not enough for today",
      "running low, enough for 9 days, under the 10 tablets you set",
      "running low, under the 10 tablets you set",
      "running low",
    ) { reasons.map { formatRunningLow(it, examplin.unit, LowStockWording.Spoken) } }
  }

  @Test
  fun theWarningRowSaysWhatIsSet() {
    val ten = Amount.parse("10")
    val asNeeded = examplin.copy(isAsNeeded = true)
    assertWords(
      "Under 7 days left",
      "Under 1 day left",
      "Under 7 days or 10 tablets left",
      "Under 1 day or 10 tablets left",
      "When none is left",
      "Under 10 tablets left",
    ) {
      listOf(
        formatLowStockSettings(LowStockSettings(), examplin),
        formatLowStockSettings(LowStockSettings(warningPeriodDays = 1), examplin),
        formatLowStockSettings(LowStockSettings(warningCount = ten), examplin),
        formatLowStockSettings(LowStockSettings(warningPeriodDays = 1, warningCount = ten), examplin),
        formatLowStockSettings(LowStockSettings(), asNeeded),
        formatLowStockSettings(LowStockSettings(warningCount = ten), asNeeded),
      )
    }
  }

  @Test
  fun stocksCardIsReadWithWhyItIsLowRightAfterWhatIsLeft() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val countedAt = Instant.parse("2026-12-14T09:00:00Z")
    val stock = Stock(fourLeft, quantity("10"), countedAt, emptyList(), LowStockSettings())
    val content = StockUiState.Content(
      medication = examplin,
      stock = stock,
      countedAt = countedAt.toLocalDateTime(TimeZone.UTC),
      refillsNewestFirst = emptyList(),
      lowReason = fewDaysLeft(4),
    )
    setContent { TabsTheme { StockCard(content, onEnterNewCount = {}) } }

    onNodeWithContentDescription(
      "Examplin, 4 tablets left, running low, enough for 4 days, counted 10 tablets on 14 December 2026",
      substring = true,
    ).assertExists()
    onNodeWithText("Running low: enough for 4 days.", useUnmergedTree = true).assertExists()
  }

  private fun assertWords(vararg expected: String, words: @Composable () -> List<String>) =
    runComposeUiTestOnAPhoneSetTo(Locale.UK) {
      var actual = emptyList<String>()
      setContent {
        actual = words()
        Column { actual.forEach { Text(it) } }
      }
      waitForIdle()
      assertEquals(expected.toList(), actual)
    }
}

private fun fewDaysLeft(daysLeft: Int) = LowStockReason.FewDaysLeft(fourLeft, daysLeft)

private fun underTen(daysLeft: Int?) = LowStockReason.UnderCount(fourLeft, daysLeft, count = Amount.parse("10"))
