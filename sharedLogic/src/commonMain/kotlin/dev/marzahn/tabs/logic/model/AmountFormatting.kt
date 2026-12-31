package dev.marzahn.tabs.logic.model

import dev.marzahn.tabs.logic.stock.StockQuantity

private class KnownUnit(val singular: String, val plural: String = "${singular}s")

private val KNOWN_UNITS_BY_WORD: Map<String, KnownUnit> =
  listOf(
    KnownUnit("tablet"),
    KnownUnit("capsule"),
    KnownUnit("patch", plural = "patches"),
    KnownUnit("drop"),
    KnownUnit("puff"),
    KnownUnit("spray"),
    KnownUnit("injection"),
    KnownUnit("sachet"),
    KnownUnit("application"),
    KnownUnit("suppository", plural = "suppositories"),
    KnownUnit("lozenge"),
    KnownUnit("dose"),
  )
    .flatMap { listOf(it.singular to it, it.plural to it) }
    .toMap()

private const val MICROGRAM_WITH_MICRO_SIGN = "\u00B5g"
private const val MICROGRAM_WITH_GREEK_MU = "\u03BCg"

private val MEASURES =
  setOf("ml", "l", "mcg", MICROGRAM_WITH_MICRO_SIGN, MICROGRAM_WITH_GREEK_MU, "mg", "g", "kg", "iu", "%")

private val FRACTION_SYMBOLS_BY_DECIMALS = mapOf("25" to "¼", "5" to "½", "75" to "¾")

fun formatAmountWithUnit(amount: Amount, unit: String): String =
  formatStockQuantity(StockQuantity.of(amount), unit)

fun formatStockQuantity(quantity: StockQuantity, unit: String): String =
  "${formatStockNumber(quantity, unit)} ${unitWord(unit, isPlural = quantity.isAboveOne())}"

fun formatStockNumber(quantity: StockQuantity, unit: String): String {
  val decimal = quantity.toDecimalString()
  return if (isMeasure(unit)) decimal else decimal.withFractionSymbol()
}

fun formatUnitWithoutNumber(unit: String): String = unitWord(unit, isPlural = true)

fun takesPluralVerb(amount: Amount, unit: String): Boolean =
  !isMeasure(unit) && StockQuantity.of(amount).isAboveOne()

private fun isMeasure(unit: String): Boolean = unit.trim().lowercase() in MEASURES

private fun unitWord(unit: String, isPlural: Boolean): String {
  val typed = unit.trim()
  val known = KNOWN_UNITS_BY_WORD[typed.lowercase()] ?: return typed
  return if (isPlural) known.plural else known.singular
}

private fun StockQuantity.isAboveOne(): Boolean = whole > 1 || (whole == 1L && fraction > 0)

private fun String.withFractionSymbol(): String {
  val symbol = FRACTION_SYMBOLS_BY_DECIMALS[substringAfter('.', "")] ?: return this
  val whole = substringBefore('.')
  return if (whole == "0") symbol else "$whole$symbol"
}
