package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.stock.StockQuantity
import kotlin.test.Test
import kotlin.test.assertEquals

class StockFormattingTest {

  @Test
  fun aQuantityReadsLikeAnAmountInItsUnit() {
    assertEquals("33 tablets", quantityText("33", "tablet"))
    assertEquals("1 tablet", quantityText("1", "tablet"))
    assertEquals("½ tablet", quantityText("0.5", "tablet"))
    assertEquals("10½ tablets", quantityText("10.5", "tablet"))
    assertEquals("2.5 ml", quantityText("2.5", "ml"))
    assertEquals("12 wafer", quantityText("12", "wafer"))
  }

  @Test
  fun aKnownUnitAloneIsPluralAndAnyOtherStaysAsTyped() {
    assertEquals("tablets", pluralUnit("tablet"))
    assertEquals("patches", pluralUnit("Patch"))
    assertEquals("ml", pluralUnit("ml"))
    assertEquals("wafer", pluralUnit("wafer"))
  }

  private fun quantityText(decimal: String, unit: String): String =
    formatStockQuantity(StockQuantity.of(checkNotNull(Amount.parseOrNull(decimal))), unit)
}
