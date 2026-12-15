package dev.marzahn.tabs.logic.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AmountFormattingTest {
  @Test
  fun formatsVulgarFractionsForTabletsAndCapsules() {
    assertEquals("\u00bd tablet", formatAmountWithUnit(Amount.parse("0.5"), "tablet"))
    assertEquals("\u00bc capsule", formatAmountWithUnit(Amount.parse("0.25"), "capsule"))
    assertEquals("1\u00be tablets", formatAmountWithUnit(Amount.parse("1.75"), "tablet"))
    assertEquals("1.33 tablets", formatAmountWithUnit(Amount.parse("1.33"), "tablet"))
  }

  @Test
  fun formatsDecimalAmountsForNonFractionalUnits() {
    assertEquals("2.5 ml", formatAmountWithUnit(Amount.parse("2.5"), "ml"))
    assertEquals("0.25 ml", formatAmountWithUnit(Amount.parse("0.25"), "ml"))
    assertEquals("1 ml", formatAmountWithUnit(Amount.parse("1.0"), "ml"))
  }

  @Test
  fun pluralisesKnownUnitsAndPreservesCustomUnits() {
    assertEquals("1 tablet", formatAmountWithUnit(Amount.parse("1"), "tablet"))
    assertEquals("2 tablets", formatAmountWithUnit(Amount.parse("2"), "tablet"))
    assertEquals("2 patches", formatAmountWithUnit(Amount.parse("2"), "patch"))
    assertEquals("3 drops", formatAmountWithUnit(Amount.parse("3"), "drop"))
    assertEquals("2 scoop", formatAmountWithUnit(Amount.parse("2"), "scoop"))
  }
}
