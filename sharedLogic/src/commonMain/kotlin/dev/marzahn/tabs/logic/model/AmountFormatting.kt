package dev.marzahn.tabs.logic.model

private val ONE_AMOUNT: Amount = Amount.parse("1")

private val FORM_BY_UNIT: Map<String, MedicationForm> =
  MedicationForm.entries
    .mapNotNull { form -> form.defaultUnit?.let { it.lowercase() to form } }
    .toMap()

fun formatAmountWithUnit(amount: Amount, unit: String): String {
  val form = FORM_BY_UNIT[unit.lowercase()]
  val quantity = formatAmountQuantity(amount, usesVulgarFractions = form?.usesVulgarFractions == true)
  val formattedUnit = formatUnitForAmount(amount, unit, form)
  return "$quantity $formattedUnit"
}

fun formatAmountQuantity(amount: Amount, usesVulgarFractions: Boolean): String {
  val trimmed = trimTrailingFractionZeros(amount.toDecimalString())
  if (!usesVulgarFractions) return trimmed
  return formatVulgarFraction(trimmed)
}

private fun formatVulgarFraction(trimmed: String): String {
  val dotIndex = trimmed.indexOf('.')
  val fractionSymbol = if (dotIndex >= 0) {
    when (trimmed.substring(dotIndex + 1)) {
      "25" -> "\u00bc"
      "5" -> "\u00bd"
      "75" -> "\u00be"
      else -> null
    }
  } else {
    null
  }
  return if (fractionSymbol == null) {
    trimmed
  } else {
    val whole = trimmed.substring(0, dotIndex)
    if (whole == "0") fractionSymbol else "$whole$fractionSymbol"
  }
}

private fun trimTrailingFractionZeros(decimal: String): String =
  if (decimal.contains('.')) decimal.trimEnd('0').trimEnd('.') else decimal

private fun formatUnitForAmount(amount: Amount, unit: String, form: MedicationForm?): String {
  if (amount <= ONE_AMOUNT) return unit
  return form?.pluralUnit ?: unit
}
