package dev.marzahn.tabs.logic.model

import dev.marzahn.tabs.logic.stock.StockQuantity
import kotlin.test.Test
import kotlin.test.assertEquals

class AmountFormattingTest {
  @Test
  fun aKnownUnitFitsTheAmountHoweverItWasTyped() {
    listOf("spray", "Sprays", " SPRAY ").forEach { typed ->
      assertReads(typed, "0.5" to "½ spray", "1" to "1 spray", "1.5" to "1½ sprays", "2" to "2 sprays")
    }
    assertReads("suppository", "1" to "1 suppository", "2" to "2 suppositories")
    assertReads("Patches", "1" to "1 patch", "2" to "2 patches")
  }

  @Test
  fun aUnitTabsDoesNotKnowStaysAsTyped() {
    assertReads("scoop", "0.5" to "½ scoop", "1" to "1 scoop", "2" to "2 scoop")
    assertReads("Scoops", "1" to "1 Scoops", "2" to "2 Scoops")
  }

  @Test
  fun quartersAndHalvesReadAsFractionsAfterAnyWholeNumber() {
    assertReads(
      "tablet",
      "0.25" to "¼ tablet",
      "0.5" to "½ tablet",
      "0.75" to "¾ tablet",
      "2.5" to "2½ tablets",
      "10.50" to "10½ tablets",
      "1000.25" to "1000¼ tablets",
      "1.33" to "1.33 tablets",
      "0.05" to "0.05 tablet",
    )
  }

  @Test
  fun aMeasureIsAlwaysADecimalAndStaysAsTyped() {
    assertReads("ml", "0.5" to "0.5 ml", "2.50" to "2.5 ml", "5" to "5 ml", "1000" to "1000 ml")
    assertReads("IU", "0.25" to "0.25 IU", "100" to "100 IU")
  }

  @Test
  fun microgramsAreAMeasureWithTheMicroSignAndWithTheGreekLetter() {
    listOf("\u00B5g", "\u03BCg").forEach { typed ->
      assertReads(typed, "0.5" to "0.5 $typed", "2.25" to "2.25 $typed")
      assertEquals(false, takesPluralVerb(Amount.parse("2"), typed))
    }
  }

  @Test
  fun aStockQuantityTooLongForAnAmountStillFitsItsUnit() {
    val quantity = StockQuantity.parse("9.666666666666667")

    assertEquals("9.666666666666667 tablets", formatStockQuantity(quantity, "tablet"))
    assertEquals("9.666666666666667 sprays", formatStockQuantity(quantity, "Spray"))
  }

  @Test
  fun zerosAtTheEndDoNotMakeOnePlural() {
    assertReads("tablet", "1.00" to "1 tablet", "10" to "10 tablets")
    assertEquals(false, takesPluralVerb(Amount.parse("1.00"), "tablet"))
  }

  @Test
  fun withoutANumberAKnownUnitIsPluralAndAnyOtherStaysAsTyped() {
    val shownByTyped = mapOf(
      "tablet" to "tablets",
      "Spray" to "sprays",
      "suppositories" to "suppositories",
      "ml" to "ml",
      "Scoop" to "Scoop",
    )

    assertEquals(shownByTyped, shownByTyped.mapValues { (typed, _) -> formatUnitWithoutNumber(typed) })
  }

  private fun assertReads(unit: String, vararg textByAmount: Pair<String, String>) =
    assertEquals(
      textByAmount.toList(),
      textByAmount.map { (amount, _) -> amount to formatAmountWithUnit(Amount.parse(amount), unit) },
    )
}
