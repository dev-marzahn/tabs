package dev.marzahn.tabs.logic.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = AmountSerializer::class)
class Amount private constructor(
  val unscaledValue: Long,
  val scale: Int,
) : Comparable<Amount> {

  fun toDecimalString(): String {
    if (scale == 0) return unscaledValue.toString()
    val digits = unscaledValue.toString().padStart(scale + 1, '0')
    val splitIndex = digits.length - scale
    return "${digits.substring(0, splitIndex)}.${digits.substring(splitIndex)}"
  }

  override fun compareTo(other: Amount): Int {
    val leftDivisor = POWERS_OF_TEN[scale]
    val rightDivisor = POWERS_OF_TEN[other.scale]
    val wholeDiff = (unscaledValue / leftDivisor).compareTo(other.unscaledValue / rightDivisor)
    if (wholeDiff != 0) return wholeDiff
    val maxScale = maxOf(scale, other.scale)
    val leftFrac = (unscaledValue % leftDivisor) * POWERS_OF_TEN[maxScale - scale]
    val rightFrac = (other.unscaledValue % rightDivisor) * POWERS_OF_TEN[maxScale - other.scale]
    val fracDiff = leftFrac.compareTo(rightFrac)
    return if (fracDiff != 0) fracDiff else scale.compareTo(other.scale)
  }

  override fun equals(other: Any?): Boolean =
    other is Amount && unscaledValue == other.unscaledValue && scale == other.scale

  override fun hashCode(): Int = 31 * unscaledValue.hashCode() + scale

  override fun toString(): String = toDecimalString()

  companion object {
    private const val MAX_DECIMAL_DIGITS = 15
    private const val MAX_UNSCALED_VALUE = 999_999_999_999_999L
    private val POWERS_OF_TEN = LongArray(MAX_DECIMAL_DIGITS + 1).apply {
      this[0] = 1L
      for (i in 1..MAX_DECIMAL_DIGITS) {
        this[i] = this[i - 1] * 10L
      }
    }
    private val decimalPattern = Regex("""^\d+(?:\.\d+)?$""")

    fun of(unscaledValue: Long, scale: Int): Amount =
      requireNotNull(ofOrNull(unscaledValue, scale)) { "Invalid amount" }

    fun ofOrNull(unscaledValue: Long, scale: Int): Amount? =
      if (unscaledValue in 1L..MAX_UNSCALED_VALUE && scale in 0..MAX_DECIMAL_DIGITS) {
        Amount(unscaledValue, scale)
      } else {
        null
      }

    fun parse(text: String): Amount =
      requireNotNull(parseOrNull(text)) { "Invalid amount" }

    fun parseOrNull(text: String): Amount? {
      val trimmed = text.trim()
      val fractionLength = trimmed.substringAfter('.', "").length
      val validFormat = decimalPattern.matches(trimmed) && fractionLength <= MAX_DECIMAL_DIGITS
      if (!validFormat) return null
      val digits = trimmed.replace(".", "").trimStart('0')
      val value = digits
        .takeIf { it.isNotEmpty() && it.length <= MAX_DECIMAL_DIGITS }
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
      return value?.let { Amount(it, fractionLength) }
    }
  }
}

object AmountSerializer : KSerializer<Amount> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("dev.marzahn.tabs.logic.model.Amount", PrimitiveKind.STRING)

  override fun serialize(encoder: Encoder, value: Amount) {
    encoder.encodeString(value.toDecimalString())
  }

  override fun deserialize(decoder: Decoder): Amount = Amount.parse(decoder.decodeString())
}
