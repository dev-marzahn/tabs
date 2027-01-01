package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_next_day_time
import dev.marzahn.tabs.ui.resources.home_next_tomorrow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.stringResource

private const val TOMORROW_OFFSET_DAYS = 1
private const val WEEK_END_OFFSET_DAYS = 6

private val WeekdayFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
}

private val ShortDateFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_ABBREVIATED)
}

internal sealed interface NextDoseWhen {
  data class Tomorrow(val timeText: String) : NextDoseWhen
  data class Weekday(val dayName: String, val timeText: String) : NextDoseWhen
  data class Date(val dateText: String, val timeText: String) : NextDoseWhen
}

internal fun classifyNextDoseWhen(
  dueAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): NextDoseWhen {
  val timeText = formatClockTime(dueAt.time, is24Hour)
  val daysAhead = today.daysUntil(dueAt.date)
  return when {
    daysAhead == TOMORROW_OFFSET_DAYS -> NextDoseWhen.Tomorrow(timeText)
    daysAhead in (TOMORROW_OFFSET_DAYS + 1)..WEEK_END_OFFSET_DAYS ->
      NextDoseWhen.Weekday(dueAt.date.format(WeekdayFormat), timeText)
    else -> NextDoseWhen.Date(dueAt.date.format(ShortDateFormat), timeText)
  }
}

@Composable
internal fun formatNextDoseWhen(
  dueAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): String =
  when (val nextWhen = classifyNextDoseWhen(dueAt, today, is24Hour)) {
    is NextDoseWhen.Tomorrow -> stringResource(Res.string.home_next_tomorrow, nextWhen.timeText)
    is NextDoseWhen.Weekday -> stringResource(Res.string.home_next_day_time, nextWhen.dayName, nextWhen.timeText)
    is NextDoseWhen.Date -> stringResource(Res.string.home_next_day_time, nextWhen.dateText, nextWhen.timeText)
  }
