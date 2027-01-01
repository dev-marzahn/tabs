package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Medication
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char

internal const val TABULAR_FIGURES = "tnum"
internal const val STACKED_FONT_SCALE_THRESHOLD = 1.5f

private val Clock24Format = LocalTime.Format {
  hour()
  char(':')
  minute()
}

private val Clock12Format = LocalTime.Format {
  amPmHour(Padding.NONE)
  char(':')
  minute()
  char('\u00A0')
  amPmMarker("am", "pm")
}

private val FullDateFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_FULL)
}

fun Medication.displayLabel(): String =
  if (strength.isNullOrBlank()) name else "$name $strength"

fun formatClockTime(time: LocalTime, is24Hour: Boolean): String =
  if (is24Hour) time.format(Clock24Format) else time.format(Clock12Format)

fun formatFullDate(date: LocalDate): String = date.format(FullDateFormat)
