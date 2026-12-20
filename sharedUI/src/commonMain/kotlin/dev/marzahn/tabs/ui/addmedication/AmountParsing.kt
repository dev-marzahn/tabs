package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.model.Amount

private val DECIMAL_AMOUNT_REGEX = Regex("""^\d+(?:\.\d{1,2})?$""")

fun parseAmount(
  text: String,
  fraction: AmountFraction?,
  mode: AmountInputMode,
): Amount? = when (mode) {
  AmountInputMode.Fractional -> parseFractionalAmount(text.trim(), fraction)
  AmountInputMode.Decimal -> parseDecimalAmount(text.trim())
  AmountInputMode.Whole -> parseWholeAmount(text.trim())
}

private fun parseFractionalAmount(text: String, fraction: AmountFraction?): Amount? {
  val whole = when {
    text.any { it !in '0'..'9' } -> null
    text.isEmpty() -> 0L
    else -> text.toLongOrNull()
  }
  return when {
    whole == null -> null
    fraction != null -> buildFractionalAmount(whole, fraction)
    else -> Amount.ofOrNull(whole, scale = 0)
  }
}

private fun buildFractionalAmount(whole: Long, fraction: AmountFraction): Amount? {
  val maxWhole = (Long.MAX_VALUE - fraction.fractionUnits) / fraction.wholeMultiplier
  if (whole !in 0L..maxWhole) return null
  return Amount.ofOrNull(whole * fraction.wholeMultiplier + fraction.fractionUnits, fraction.scale)
}

private fun parseDecimalAmount(text: String): Amount? {
  val normalized = if (text.startsWith('.')) "0$text" else text
  return if (text.isNotEmpty() && DECIMAL_AMOUNT_REGEX.matches(normalized)) {
    Amount.parseOrNull(normalized)
  } else {
    null
  }
}

private fun parseWholeAmount(text: String): Amount? {
  val whole = text.takeIf { it.isNotEmpty() && it.all { ch -> ch in '0'..'9' } }?.toLongOrNull()
  return whole?.let { Amount.ofOrNull(it, scale = 0) }
}
