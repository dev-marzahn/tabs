package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.parseAmount

private val WholeZero = Regex("0+")
private val DecimalZero = Regex("""0+(?:\.0{1,2})?|\.0{1,2}""")

internal fun parseStockCount(
  text: String,
  fraction: AmountFraction?,
  mode: AmountInputMode,
): StockQuantity? {
  val amount = parseAmount(text, fraction, mode)
  return when {
    amount != null -> StockQuantity.of(amount)
    fraction == null && isTypedZero(text.trim(), mode) -> StockQuantity.ZERO
    else -> null
  }
}

private fun isTypedZero(text: String, mode: AmountInputMode): Boolean = when (mode) {
  AmountInputMode.Decimal -> DecimalZero.matches(text)
  AmountInputMode.Fractional, AmountInputMode.Whole -> WholeZero.matches(text)
}
