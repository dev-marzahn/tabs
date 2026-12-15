package dev.marzahn.tabs.logic.doses

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_DAY = 24L * 60L

internal fun startOfDay(
  date: LocalDate,
  timeZone: TimeZone,
): Instant = resolveFireInstant(LocalDateTime(date, LocalTime(0, 0)), timeZone)

internal fun resolveFireInstant(
  scheduledAt: LocalDateTime,
  timeZone: TimeZone,
): Instant {
  val candidate = scheduledAt.toInstant(timeZone)
  if (candidate.toLocalDateTime(timeZone) == scheduledAt) {
    return candidate
  }
  return findFirstMinuteAfterGap(scheduledAt, candidate, timeZone)
}

internal fun truncateToMinute(instant: Instant): Instant =
  Instant.fromEpochSeconds((instant.epochSeconds / SECONDS_PER_MINUTE) * SECONDS_PER_MINUTE)

private fun findFirstMinuteAfterGap(
  target: LocalDateTime,
  candidateAfterGap: Instant,
  timeZone: TimeZone,
): Instant {
  var hiMinute = candidateAfterGap.epochSeconds / SECONDS_PER_MINUTE
  var loMinute = hiMinute - MINUTES_PER_DAY
  while (loMinute + 1L < hiMinute) {
    val midMinute = (loMinute + hiMinute) / 2L
    val midLocal = Instant.fromEpochSeconds(midMinute * SECONDS_PER_MINUTE).toLocalDateTime(timeZone)
    if (midLocal >= target) {
      hiMinute = midMinute
    } else {
      loMinute = midMinute
    }
  }
  return Instant.fromEpochSeconds(hiMinute * SECONDS_PER_MINUTE)
}
