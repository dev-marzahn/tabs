package dev.marzahn.tabs.ui.history

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryFormattingTest {

  private val today = LocalDate(2026, 12, 15)

  @Test
  fun classifyHistoryDayReturnsTodayYesterdaySameYearAndOtherYear() {
    assertEquals(HistoryDayLabel.Today, classifyHistoryDay(LocalDate(2026, 12, 15), today))
    assertEquals(HistoryDayLabel.Yesterday, classifyHistoryDay(LocalDate(2026, 12, 14), today))
    assertEquals(
      HistoryDayLabel.Formatted("Tuesday 8 December"),
      classifyHistoryDay(LocalDate(2026, 12, 8), today),
    )
    assertEquals(
      HistoryDayLabel.Formatted("Monday 8 December 2025"),
      classifyHistoryDay(LocalDate(2025, 12, 8), today),
    )
  }

  @Test
  fun formatTakenLabelValueOmitsDateOnSameDayAndAddsDateOnOtherDay() {
    val doseDate = LocalDate(2026, 12, 8)
    assertEquals(
      "08:03",
      formatTakenLabelValue(LocalDateTime(2026, 12, 8, 8, 3), doseDate, today, is24Hour = true),
    )
    assertEquals(
      "8:03\u00A0am",
      formatTakenLabelValue(LocalDateTime(2026, 12, 8, 8, 3), doseDate, today, is24Hour = false),
    )
    assertEquals(
      "9 Dec 07:50",
      formatTakenLabelValue(LocalDateTime(2026, 12, 9, 7, 50), doseDate, today, is24Hour = true),
    )
    assertEquals(
      "9 Dec 2025 07:50",
      formatTakenLabelValue(LocalDateTime(2025, 12, 9, 7, 50), LocalDate(2025, 12, 8), today, is24Hour = true),
    )
  }

  @Test
  fun formatWeekdayShortDateFollowsUkFormat() {
    assertEquals("Tue 8 Dec", formatWeekdayShortDate(LocalDate(2026, 12, 8)))
  }
}
