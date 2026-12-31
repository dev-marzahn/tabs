package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Amount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountEditorLogicTest {

  @Test
  fun splitsSupportedFractionsWhenFormUsesVulgarFractions() {
    assertEquals(
      AmountEditorParts(wholeText = "", fraction = FractionOption.Quarter),
      splitAmountForEditor(Amount.parse("0.25"), supportsFractions = true),
    )
    assertEquals(
      AmountEditorParts(wholeText = "", fraction = FractionOption.Half),
      splitAmountForEditor(Amount.parse("0.5"), supportsFractions = true),
    )
    assertEquals(
      AmountEditorParts(wholeText = "", fraction = FractionOption.ThreeQuarters),
      splitAmountForEditor(Amount.parse("0.75"), supportsFractions = true),
    )
    assertEquals(
      AmountEditorParts(wholeText = "1", fraction = FractionOption.Half),
      splitAmountForEditor(Amount.parse("1.5"), supportsFractions = true),
    )
    assertEquals(
      AmountEditorParts(wholeText = "2", fraction = null),
      splitAmountForEditor(Amount.parse("2"), supportsFractions = true),
    )
    assertEquals(
      AmountEditorParts(wholeText = "0.33", fraction = null),
      splitAmountForEditor(Amount.parse("0.33"), supportsFractions = true),
    )
  }

  @Test
  fun keepsDecimalAsTextWhenFractionsAreUnsupported() {
    assertEquals(
      AmountEditorParts(wholeText = "2.5", fraction = null),
      splitAmountForEditor(Amount.parse("2.5"), supportsFractions = false),
    )
  }

  @Test
  fun parsesDotAndCommaDecimalSeparators() {
    assertEquals(Amount.parse("2.5"), parseEditorAmount("2.5", fraction = null))
    assertEquals(Amount.parse("2.5"), parseEditorAmount("2,5", fraction = null))
    assertEquals(Amount.parse("0.75"), parseEditorAmount(" 0,75 ", fraction = null))
    assertNull(parseEditorAmount("1,2.3", fraction = null))
    assertNull(parseEditorAmount("1,2,3", fraction = null))
    assertNull(parseEditorAmount("0", fraction = null))
    assertNull(parseEditorAmount("0,0", fraction = null))
    assertNull(parseEditorAmount("", fraction = null))
  }

  @Test
  fun parsesWholeNumberCombinedWithFractionOption() {
    assertEquals(Amount.parse("0.25"), parseEditorAmount("", FractionOption.Quarter))
    assertEquals(Amount.parse("0.5"), parseEditorAmount(" ", FractionOption.Half))
    assertEquals(Amount.parse("1.75"), parseEditorAmount("1", FractionOption.ThreeQuarters))
    assertNull(parseEditorAmount("1.5", FractionOption.Half))
    assertNull(parseEditorAmount("1,5", FractionOption.Half))
  }
}
