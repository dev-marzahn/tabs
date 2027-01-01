package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.Amount

private const val FRACTION_DIGITS = 15
private const val FRACTIONS_PER_WHOLE = 1_000_000_000_000_000L

@ConsistentCopyVisibility
data class StockQuantity internal constructor(
  internal val whole: Long,
  internal val fraction: Long,
) {
  fun toDecimalString(): String {
    val decimals = fraction.toString().padStart(FRACTION_DIGITS, '0').trimEnd('0')
    return if (decimals.isEmpty()) whole.toString() else "$whole.$decimals"
  }

  override fun toString(): String = toDecimalString()

  companion object {
    val ZERO = StockQuantity(whole = 0, fraction = 0)

    fun of(amount: Amount): StockQuantity = parse(amount.toDecimalString())

    private val decimalPattern = Regex("""\d+(?:\.\d{1,$FRACTION_DIGITS})?""")

    internal fun parse(text: String): StockQuantity {
      require(decimalPattern.matches(text)) { "Invalid Stock quantity" }
      return StockQuantity(
        whole = text.substringBefore('.').toLong(),
        fraction = text.substringAfter('.', "").padEnd(FRACTION_DIGITS, '0').toLong(),
      )
    }
  }
}

internal class StockBalance private constructor(
  private val whole: Long,
  private val fraction: Long,
) {
  val isNegative: Boolean
    get() = whole < 0

  operator fun plus(quantity: StockQuantity): StockBalance =
    normalized(whole + quantity.whole, fraction + quantity.fraction)

  operator fun minus(quantity: StockQuantity): StockBalance =
    normalized(whole - quantity.whole, fraction - quantity.fraction)

  fun toLevel(): StockLevel =
    when {
      isNegative -> StockLevel.TakenBeyondCount(normalized(-whole, -fraction).toQuantity())
      whole == 0L && fraction == 0L -> StockLevel.NoneLeft
      else -> StockLevel.Left(toQuantity())
    }

  private fun toQuantity(): StockQuantity = StockQuantity(whole, fraction)

  companion object {
    val ZERO = StockBalance(whole = 0, fraction = 0)

    private fun normalized(whole: Long, fraction: Long): StockBalance =
      StockBalance(
        whole = whole + fraction.floorDiv(FRACTIONS_PER_WHOLE),
        fraction = fraction.mod(FRACTIONS_PER_WHOLE),
      )
  }
}
