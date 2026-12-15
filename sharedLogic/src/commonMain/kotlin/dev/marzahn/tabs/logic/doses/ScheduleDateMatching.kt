package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

internal fun Schedule.matchesDate(date: LocalDate): Boolean {
  val inRange = date >= startDate && (endDate == null || date <= endDate)
  return inRange && when (val pattern = dayPattern) {
    DayPattern.Daily -> true
    is DayPattern.Weekdays -> date.dayOfWeek in pattern.days
    is DayPattern.EveryNDays -> {
      val anchor = patternAnchorDate ?: startDate
      val offset = anchor.daysUntil(date)
      offset >= 0 && offset % pattern.intervalDays == 0
    }
  }
}

internal fun Schedule.firstMatchingDateOnOrAfter(fromDate: LocalDate): LocalDate? {
  val start = maxOf(fromDate, startDate)
  val end = endDate
  val candidate = if (end != null && start > end) {
    null
  } else {
    when (val pattern = dayPattern) {
      DayPattern.Daily -> start
      is DayPattern.Weekdays -> nextWeekdayOnOrAfter(start, pattern.days)
      is DayPattern.EveryNDays -> {
        val anchor = patternAnchorDate ?: startDate
        val effectiveStart = maxOf(start, anchor)
        val offset = anchor.daysUntil(effectiveStart)
        val remainder = offset % pattern.intervalDays
        if (remainder == 0) {
          effectiveStart
        } else {
          effectiveStart.plus(pattern.intervalDays - remainder, DateTimeUnit.DAY)
        }
      }
    }
  }
  return candidate?.takeIf { end == null || it <= end }
}

internal fun Schedule.nextMatchingDateAfter(currentMatchingDate: LocalDate): LocalDate? {
  val next = when (val pattern = dayPattern) {
    DayPattern.Daily -> currentMatchingDate.plus(1, DateTimeUnit.DAY)
    is DayPattern.Weekdays -> nextWeekdayOnOrAfter(currentMatchingDate.plus(1, DateTimeUnit.DAY), pattern.days)
    is DayPattern.EveryNDays -> currentMatchingDate.plus(pattern.intervalDays, DateTimeUnit.DAY)
  }
  val end = endDate
  return next.takeIf { end == null || it <= end }
}

private fun nextWeekdayOnOrAfter(fromDate: LocalDate, days: Set<DayOfWeek>): LocalDate {
  var candidate = fromDate
  while (candidate.dayOfWeek !in days) {
    candidate = candidate.plus(1, DateTimeUnit.DAY)
  }
  return candidate
}
