package dev.marzahn.tabs.logic.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AmountTest {
  @Test
  fun halvesQuartersWholeAndDecimalsRoundTripUnchanged() {
    val samples = listOf(
      "0.25",
      "0.5",
      "0.50",
      "0.75",
      "1",
      "1.00",
      "1.25",
      "1.5",
      "1.75",
      "2",
      "2.5",
      "2.50",
      "0.125",
      "12.34",
    )
    for (sample in samples) {
      val parsed = Amount.parse(sample)
      assertEquals(sample, parsed.toDecimalString())
      assertEquals(parsed, Amount.parse(parsed.toDecimalString()))
    }
  }

  @Test
  fun trailingZerosArePreservedAsEntered() {
    val entered = Amount.parse("2.50")
    val shorter = Amount.parse("2.5")
    assertEquals("2.50", entered.toDecimalString())
    assertNotEquals(shorter, entered)
    assertTrue(shorter < entered)
    assertTrue(entered > shorter)
    assertEquals("1.00", Amount.parse("1.00").toDecimalString())
  }

  @Test
  fun compareToIsConsistentWithEqualsAndHashCode() {
    val samples = listOf(
      Amount.parse("0.5"),
      Amount.parse("0.50"),
      Amount.parse("2.5"),
      Amount.parse("2.50"),
      Amount.parse("2.500"),
      Amount.parse("0.000000000000001"),
      Amount.parse("999999999999999"),
    )
    for (left in samples) {
      for (right in samples) {
        val equal = left == right
        assertEquals(equal, left.compareTo(right) == 0)
        if (equal) {
          assertEquals(left.hashCode(), right.hashCode())
        }
      }
    }
    assertEquals(samples.size, samples.toSet().size)
    assertEquals(
      listOf("2.5", "2.50", "2.500"),
      listOf(Amount.parse("2.500"), Amount.parse("2.5"), Amount.parse("2.50"))
        .sorted()
        .map { it.toDecimalString() },
    )
  }

  @Test
  fun orderingFollowsExactNumericValueWithoutOverflow() {
    val ordered = listOf(
      Amount.parse("0.0001"),
      Amount.parse("0.125"),
      Amount.parse("0.25"),
      Amount.parse("0.5"),
      Amount.parse("0.75"),
      Amount.parse("1"),
      Amount.parse("1.25"),
      Amount.parse("2.5"),
      Amount.parse("10"),
      Amount.parse("999999999999999"),
    )
    assertEquals(ordered, ordered.reversed().sorted())
    assertTrue(Amount.parse("0.25") < Amount.parse("0.5"))
    assertTrue(Amount.parse("2.5") > Amount.parse("2"))
    assertTrue(Amount.parse("999999999999999") > Amount.parse("0.0001"))
    assertTrue(Amount.parse("0.0001") < Amount.parse("999999999999999"))
  }

  @Test
  fun rejectsZeroNegativeMalformedAndOverlongInputs() {
    val invalid = listOf(
      "",
      " ",
      "0",
      "0.0",
      "0.00",
      "-1",
      "-0.5",
      "1.",
      "1.2.3",
      "abc",
      "1,5",
      "0.0000000000000001",
      "1000000000000000",
    )
    for (sample in invalid) {
      assertNull(Amount.parseOrNull(sample), "Expected null for '$sample'")
      assertFailsWith<IllegalArgumentException> { Amount.parse(sample) }
    }
  }

  @Test
  fun ofAndOfOrNullBuildExactAmountFromIntegersAndRejectInvalidValues() {
    assertEquals(Amount.parse("0.25"), Amount.of(25L, 2))
    assertEquals(Amount.parse("0.5"), Amount.of(5L, 1))
    assertEquals(Amount.parse("1.75"), Amount.of(175L, 2))
    assertEquals(Amount.parse("2"), Amount.of(2L, 0))
    assertEquals(Amount.parse("1.75"), Amount.ofOrNull(175L, 2))
    assertNull(Amount.ofOrNull(0L, 0))
    assertNull(Amount.ofOrNull(-5L, 1))
    assertNull(Amount.ofOrNull(1L, -1))
    assertNull(Amount.ofOrNull(1L, 16))
    assertNull(Amount.ofOrNull(1_000_000_000_000_000L, 0))
    assertFailsWith<IllegalArgumentException> { Amount.of(0L, 0) }
    assertFailsWith<IllegalArgumentException> { Amount.of(-5L, 1) }
    assertFailsWith<IllegalArgumentException> { Amount.of(1L, -1) }
    assertFailsWith<IllegalArgumentException> { Amount.of(1L, 16) }
    assertFailsWith<IllegalArgumentException> { Amount.of(1_000_000_000_000_000L, 0) }
  }
}
