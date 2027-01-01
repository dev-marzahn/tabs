package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_date_day_month
import dev.marzahn.tabs.ui.resources.common_date_long
import dev.marzahn.tabs.ui.resources.common_date_short
import dev.marzahn.tabs.ui.resources.common_month_full_apr
import dev.marzahn.tabs.ui.resources.common_month_full_aug
import dev.marzahn.tabs.ui.resources.common_month_full_dec
import dev.marzahn.tabs.ui.resources.common_month_full_feb
import dev.marzahn.tabs.ui.resources.common_month_full_jan
import dev.marzahn.tabs.ui.resources.common_month_full_jul
import dev.marzahn.tabs.ui.resources.common_month_full_jun
import dev.marzahn.tabs.ui.resources.common_month_full_mar
import dev.marzahn.tabs.ui.resources.common_month_full_may
import dev.marzahn.tabs.ui.resources.common_month_full_nov
import dev.marzahn.tabs.ui.resources.common_month_full_oct
import dev.marzahn.tabs.ui.resources.common_month_full_sep
import dev.marzahn.tabs.ui.resources.common_month_short_apr
import dev.marzahn.tabs.ui.resources.common_month_short_aug
import dev.marzahn.tabs.ui.resources.common_month_short_dec
import dev.marzahn.tabs.ui.resources.common_month_short_feb
import dev.marzahn.tabs.ui.resources.common_month_short_jan
import dev.marzahn.tabs.ui.resources.common_month_short_jul
import dev.marzahn.tabs.ui.resources.common_month_short_jun
import dev.marzahn.tabs.ui.resources.common_month_short_mar
import dev.marzahn.tabs.ui.resources.common_month_short_may
import dev.marzahn.tabs.ui.resources.common_month_short_nov
import dev.marzahn.tabs.ui.resources.common_month_short_oct
import dev.marzahn.tabs.ui.resources.common_month_short_sep
import dev.marzahn.tabs.ui.resources.common_weekday_full_fri
import dev.marzahn.tabs.ui.resources.common_weekday_full_mon
import dev.marzahn.tabs.ui.resources.common_weekday_full_sat
import dev.marzahn.tabs.ui.resources.common_weekday_full_sun
import dev.marzahn.tabs.ui.resources.common_weekday_full_thu
import dev.marzahn.tabs.ui.resources.common_weekday_full_tue
import dev.marzahn.tabs.ui.resources.common_weekday_full_wed
import dev.marzahn.tabs.ui.resources.common_weekday_short_fri
import dev.marzahn.tabs.ui.resources.common_weekday_short_mon
import dev.marzahn.tabs.ui.resources.common_weekday_short_sat
import dev.marzahn.tabs.ui.resources.common_weekday_short_sun
import dev.marzahn.tabs.ui.resources.common_weekday_short_thu
import dev.marzahn.tabs.ui.resources.common_weekday_short_tue
import dev.marzahn.tabs.ui.resources.common_weekday_short_wed
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DAYS_IN_WEEK = 7

sealed interface NextDoseWhen {
  data class Today(val timeText: String) : NextDoseWhen

  data class Tomorrow(val timeText: String) : NextDoseWhen

  data class Weekday(val dayOfWeek: DayOfWeek, val timeText: String) : NextDoseWhen

  data class Date(val date: LocalDate, val timeText: String) : NextDoseWhen
}

data class NextDoseMessageResources(
  val today: StringResource,
  val tomorrow: StringResource,
  val weekday: StringResource,
  val date: StringResource,
)

fun classifyNextDoseWhen(
  nextDoseAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): NextDoseWhen {
  val timeText = formatClockTime(nextDoseAt.time, is24Hour)
  val nextDate = nextDoseAt.date
  val tomorrow = today.plus(1, DateTimeUnit.DAY)
  return when {
    nextDate == today -> NextDoseWhen.Today(timeText)
    nextDate == tomorrow -> NextDoseWhen.Tomorrow(timeText)
    today.daysUntil(nextDate) in 2 until DAYS_IN_WEEK ->
      NextDoseWhen.Weekday(nextDate.dayOfWeek, timeText)
    else -> NextDoseWhen.Date(nextDate, timeText)
  }
}

@Composable
fun formatNextDoseMessage(
  medicationName: String,
  nextDoseAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
  resources: NextDoseMessageResources,
): String = when (val doseWhen = classifyNextDoseWhen(nextDoseAt, today, is24Hour)) {
  is NextDoseWhen.Today -> stringResource(resources.today, medicationName, doseWhen.timeText)
  is NextDoseWhen.Tomorrow -> stringResource(resources.tomorrow, medicationName, doseWhen.timeText)
  is NextDoseWhen.Weekday -> stringResource(
    resources.weekday,
    medicationName,
    stringResource(fullWeekdayRes(doseWhen.dayOfWeek)),
    doseWhen.timeText,
  )
  is NextDoseWhen.Date -> stringResource(
    resources.date,
    medicationName,
    stringResource(
      Res.string.common_date_day_month,
      doseWhen.date.day,
      stringResource(fullMonthRes(doseWhen.date.month)),
    ),
    doseWhen.timeText,
  )
}

@Composable
fun formatShortDate(date: LocalDate): String = stringResource(
  Res.string.common_date_short,
  date.day,
  stringResource(shortMonthRes(date.month)),
  date.year,
)

@Composable
fun formatLongDate(date: LocalDate): String = stringResource(
  Res.string.common_date_long,
  date.day,
  stringResource(fullMonthRes(date.month)),
  date.year,
)

fun fullWeekdayRes(dayOfWeek: DayOfWeek): StringResource = when (dayOfWeek) {
  DayOfWeek.MONDAY -> Res.string.common_weekday_full_mon
  DayOfWeek.TUESDAY -> Res.string.common_weekday_full_tue
  DayOfWeek.WEDNESDAY -> Res.string.common_weekday_full_wed
  DayOfWeek.THURSDAY -> Res.string.common_weekday_full_thu
  DayOfWeek.FRIDAY -> Res.string.common_weekday_full_fri
  DayOfWeek.SATURDAY -> Res.string.common_weekday_full_sat
  DayOfWeek.SUNDAY -> Res.string.common_weekday_full_sun
}

fun shortWeekdayRes(dayOfWeek: DayOfWeek): StringResource = when (dayOfWeek) {
  DayOfWeek.MONDAY -> Res.string.common_weekday_short_mon
  DayOfWeek.TUESDAY -> Res.string.common_weekday_short_tue
  DayOfWeek.WEDNESDAY -> Res.string.common_weekday_short_wed
  DayOfWeek.THURSDAY -> Res.string.common_weekday_short_thu
  DayOfWeek.FRIDAY -> Res.string.common_weekday_short_fri
  DayOfWeek.SATURDAY -> Res.string.common_weekday_short_sat
  DayOfWeek.SUNDAY -> Res.string.common_weekday_short_sun
}

fun fullMonthRes(month: Month): StringResource = when (month) {
  Month.JANUARY -> Res.string.common_month_full_jan
  Month.FEBRUARY -> Res.string.common_month_full_feb
  Month.MARCH -> Res.string.common_month_full_mar
  Month.APRIL -> Res.string.common_month_full_apr
  Month.MAY -> Res.string.common_month_full_may
  Month.JUNE -> Res.string.common_month_full_jun
  Month.JULY -> Res.string.common_month_full_jul
  Month.AUGUST -> Res.string.common_month_full_aug
  Month.SEPTEMBER -> Res.string.common_month_full_sep
  Month.OCTOBER -> Res.string.common_month_full_oct
  Month.NOVEMBER -> Res.string.common_month_full_nov
  Month.DECEMBER -> Res.string.common_month_full_dec
}

fun shortMonthRes(month: Month): StringResource = when (month) {
  Month.JANUARY -> Res.string.common_month_short_jan
  Month.FEBRUARY -> Res.string.common_month_short_feb
  Month.MARCH -> Res.string.common_month_short_mar
  Month.APRIL -> Res.string.common_month_short_apr
  Month.MAY -> Res.string.common_month_short_may
  Month.JUNE -> Res.string.common_month_short_jun
  Month.JULY -> Res.string.common_month_short_jul
  Month.AUGUST -> Res.string.common_month_short_aug
  Month.SEPTEMBER -> Res.string.common_month_short_sep
  Month.OCTOBER -> Res.string.common_month_short_oct
  Month.NOVEMBER -> Res.string.common_month_short_nov
  Month.DECEMBER -> Res.string.common_month_short_dec
}
