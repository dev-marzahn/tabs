package dev.marzahn.tabs.ui.common

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TakenTimeResolutionTest {

  private val utc = TimeZone.UTC

  @Test
  fun defaultsToCurrentMinuteOnToday() {
    val now = LocalDateTime(2026, 12, 15, 8, 3, 45).toInstant(utc)

    val resolved = resolveTakenDateTime(now = now, timeZone = utc)

    assertEquals(LocalDateTime(2026, 12, 15, 8, 3), resolved.dateTime)
    assertTrue(resolved.isNow)
    assertFalse(resolved.isLaterThanNow)
  }

  @Test
  fun rejectsFutureTimeOnTodayWhenYesterdayInferenceDisabled() {
    val now = LocalDateTime(2026, 12, 15, 0, 5).toInstant(utc)

    val resolved = resolveTakenDateTime(
      now = now,
      timeZone = utc,
      selectedTime = LocalTime(23, 52),
      allowYesterdayInference = false,
    )

    assertEquals(LocalDateTime(2026, 12, 15, 23, 52), resolved.dateTime)
    assertFalse(resolved.isNow)
    assertTrue(resolved.isLaterThanNow)
  }

  @Test
  fun infersYesterdayForBeforeMidnightTimePickedAfterMidnight() {
    val now = LocalDateTime(2026, 12, 15, 0, 5).toInstant(utc)

    val resolved = resolveTakenDateTime(
      now = now,
      timeZone = utc,
      selectedTime = LocalTime(23, 52),
      allowYesterdayInference = true,
    )

    assertEquals(LocalDateTime(2026, 12, 14, 23, 52), resolved.dateTime)
    assertFalse(resolved.isNow)
    assertFalse(resolved.isLaterThanNow)
  }

  @Test
  fun usesExplicitYesterdayDateWithFallbackDueTime() {
    val now = LocalDateTime(2026, 12, 15, 0, 5).toInstant(utc)

    val resolved = resolveTakenDateTime(
      now = now,
      timeZone = utc,
      selectedDate = LocalDate(2026, 12, 14),
      selectedTime = null,
      fallbackYesterdayTime = LocalTime(23, 50),
    )

    assertEquals(LocalDateTime(2026, 12, 14, 23, 50), resolved.dateTime)
    assertFalse(resolved.isNow)
    assertFalse(resolved.isLaterThanNow)
  }
}
