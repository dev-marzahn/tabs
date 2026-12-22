package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StockCountParsingTest {

  @Test
  fun aTypedZeroIsACountInEveryUnit() {
    AmountInputMode.entries.forEach { mode ->
      assertEquals(StockQuantity.ZERO, parseStockCount("0", null, mode), "0 as $mode")
      assertEquals(StockQuantity.ZERO, parseStockCount(" 00 ", null, mode), "00 as $mode")
    }
    listOf("0.0", "0.00", ".0").forEach {
      assertEquals(StockQuantity.ZERO, parseStockCount(it, null, AmountInputMode.Decimal), it)
    }
  }

  @Test
  fun nothingTypedIsNotZero() {
    AmountInputMode.entries.forEach { assertNull(parseStockCount("", null, it), "blank as $it") }
    assertNull(parseStockCount(".", null, AmountInputMode.Decimal))
  }

  @Test
  fun aFractionCountsWithOrWithoutAWholeNumber() {
    assertEquals(quantity("0.5"), parseStockCount("", AmountFraction.Half, AmountInputMode.Fractional))
    assertEquals(quantity("0.25"), parseStockCount("0", AmountFraction.Quarter, AmountInputMode.Fractional))
    assertEquals(quantity("33.75"), parseStockCount("33", AmountFraction.ThreeQuarters, AmountInputMode.Fractional))
  }

  @Test
  fun whatIsNoQuantityInTheUnitIsRefused() {
    assertNull(parseStockCount("1.5", null, AmountInputMode.Whole))
    assertNull(parseStockCount("0.0", null, AmountInputMode.Whole))
    assertNull(parseStockCount("-1", null, AmountInputMode.Decimal))
    assertNull(parseStockCount("1.255", null, AmountInputMode.Decimal))
  }
}
