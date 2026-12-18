package dev.marzahn.tabs.ui.history

import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatFullDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.minus

private val FullDateWithYearFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_FULL)
  char(' ')
  year()
}

private val ShortDayMonthFormat = LocalDate.Format {
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_ABBREVIATED)
}

private val ShortDayMonthYearFormat = LocalDate.Format {
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_ABBREVIATED)
  char(' ')
  year()
}

private val WeekdayShortDateFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_ABBREVIATED)
}

sealed interface HistoryDayLabel {
  data object Today : HistoryDayLabel
  data object Yesterday : HistoryDayLabel
  data class Formatted(val text: String) : HistoryDayLabel
}

internal fun classifyHistoryDay(date: LocalDate, today: LocalDate): HistoryDayLabel =
  when (date) {
    today -> HistoryDayLabel.Today
    today.minus(1, DateTimeUnit.DAY) -> HistoryDayLabel.Yesterday
    else -> HistoryDayLabel.Formatted(
      if (date.year == today.year) formatFullDate(date) else date.format(FullDateWithYearFormat),
    )
  }

internal fun formatTakenLabelValue(
  takenAt: LocalDateTime,
  doseDate: LocalDate,
  today: LocalDate,
  is24Hour: Boolean,
): String {
  val timeText = formatClockTime(takenAt.time, is24Hour)
  if (takenAt.date == doseDate) return timeText
  val dateText = formatShortDayMonth(takenAt.date, today)
  return "$dateText $timeText"
}

internal fun formatShortDayMonth(date: LocalDate, today: LocalDate): String =
  if (date.year == today.year) date.format(ShortDayMonthFormat) else date.format(ShortDayMonthYearFormat)

internal fun formatWeekdayShortDate(date: LocalDate): String = date.format(WeekdayShortDateFormat)
