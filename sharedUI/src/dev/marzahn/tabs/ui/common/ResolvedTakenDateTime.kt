package dev.marzahn.tabs.ui.common

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class ResolvedTakenDateTime(
  val dateTime: LocalDateTime,
  val isNow: Boolean,
  val isLaterThanNow: Boolean,
) {
  fun toInstant(timeZone: TimeZone): Instant = dateTime.toInstant(timeZone)
}

fun resolveTakenDateTime(
  now: Instant,
  timeZone: TimeZone,
  selectedDate: LocalDate? = null,
  selectedTime: LocalTime? = null,
  fallbackYesterdayTime: LocalTime? = null,
  allowYesterdayInference: Boolean = false,
): ResolvedTakenDateTime {
  val nowLocal = now.toLocalDateTime(timeZone)
  val today = nowLocal.date
  val yesterday = today.minus(1, DateTimeUnit.DAY)
  val nowDateTime = LocalDateTime(today, LocalTime(nowLocal.hour, nowLocal.minute))
  val truncatedSelectedTime = selectedTime?.let { LocalTime(it.hour, it.minute) }
  val date = when {
    selectedDate != null -> selectedDate
    truncatedSelectedTime != null && allowYesterdayInference && truncatedSelectedTime > nowDateTime.time -> yesterday
    else -> today
  }
  val time = truncatedSelectedTime ?: if (date == yesterday && fallbackYesterdayTime != null) {
    LocalTime(fallbackYesterdayTime.hour, fallbackYesterdayTime.minute)
  } else {
    nowDateTime.time
  }
  val resolved = LocalDateTime(date, time)
  return ResolvedTakenDateTime(
    dateTime = resolved,
    isNow = resolved == nowDateTime,
    isLaterThanNow = resolved > nowDateTime,
  )
}
