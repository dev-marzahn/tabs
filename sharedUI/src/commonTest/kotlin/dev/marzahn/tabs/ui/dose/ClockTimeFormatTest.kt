package dev.marzahn.tabs.ui.dose

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class ClockTimeFormatTest {
  @Test
  fun formatsZeroPaddedTwentyFourHourClockTime() {
    assertEquals("00:00", LocalDateTime(2026, 12, 15, 0, 0).toClockTime())
    assertEquals("08:05", LocalDateTime(2026, 12, 15, 8, 5).toClockTime())
    assertEquals("23:59", LocalDateTime(2026, 12, 15, 23, 59).toClockTime())
  }
}
