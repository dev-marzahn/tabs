package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Amount

internal enum class FractionOption(
  val label: String,
  val amount: Amount,
  val decimalSuffix: String,
) {
  Quarter(label = "¼", amount = Amount.parse("0.25"), decimalSuffix = "25"),
  Half(label = "½", amount = Amount.parse("0.5"), decimalSuffix = "5"),
  ThreeQuarters(label = "¾", amount = Amount.parse("0.75"), decimalSuffix = "75"),
}

internal data class AmountEditorParts(
  val wholeText: String,
  val fraction: FractionOption?,
)

internal fun splitAmountForEditor(
  amount: Amount,
  supportsFractions: Boolean,
): AmountEditorParts {
  val decimal = amount.toDecimalString()
  val whole = decimal.substringBefore('.')
  val frac = decimal.substringAfter('.', "").trimEnd('0')
  val matching = FractionOption.entries.firstOrNull { it.decimalSuffix == frac }
  return when {
    !supportsFractions || '.' !in decimal -> AmountEditorParts(wholeText = decimal, fraction = null)
    frac.isEmpty() -> AmountEditorParts(wholeText = whole, fraction = null)
    matching != null -> AmountEditorParts(wholeText = if (whole == "0") "" else whole, fraction = matching)
    else -> AmountEditorParts(wholeText = decimal, fraction = null)
  }
}

internal fun parseEditorAmount(
  text: String,
  fraction: FractionOption?,
): Amount? {
  val trimmed = text.trim()
  val candidate = when {
    fraction == null -> normalizeDecimalSeparator(trimmed)
    trimmed.isEmpty() -> fraction.amount.toDecimalString()
    trimmed.all { it.isDigit() } -> "$trimmed.${fraction.decimalSuffix}"
    else -> null
  }
  return candidate?.let(Amount::parseOrNull)
}

private fun normalizeDecimalSeparator(text: String): String? =
  when {
    ',' in text && '.' in text -> null
    ',' in text -> text.replace(',', '.')
    else -> text
  }
