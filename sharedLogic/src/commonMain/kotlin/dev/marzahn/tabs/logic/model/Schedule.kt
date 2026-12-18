package dev.marzahn.tabs.logic.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

sealed interface DayPattern {
  data object Daily : DayPattern

  data class Weekdays(val days: Set<DayOfWeek>) : DayPattern {
    init {
      require(days.isNotEmpty()) { "Weekdays pattern must include at least one day" }
    }
  }

  data class EveryNDays(val intervalDays: Int) : DayPattern {
    init {
      require(intervalDays >= 1) { "Interval must be at least 1 day" }
    }
  }
}

data class ScheduleTime(
  val time: LocalTime,
  val amount: Amount,
) {
  init {
    require(time.second == 0 && time.nanosecond == 0) {
      "ScheduleTime must be at minute precision"
    }
  }
}

sealed interface ScheduleClosed {
  val at: Instant

  data class ByEdit(override val at: Instant) : ScheduleClosed

  data class ByArchive(override val at: Instant) : ScheduleClosed
}

data class Schedule(
  val id: Long = 0,
  val medicationId: Long,
  val times: List<ScheduleTime>,
  val dayPattern: DayPattern,
  val startDate: LocalDate,
  val endDate: LocalDate? = null,
  val effectiveFrom: Instant,
  val closed: ScheduleClosed? = null,
  val patternAnchorDate: LocalDate? = null,
  val retainedUnit: String? = null,
) {
  val isActive: Boolean
    get() = closed == null

  init {
    require(times.isNotEmpty()) { "Schedule must have at least one time" }
    require(times.map { it.time }.distinct().size == times.size) {
      "Schedule times must be distinct"
    }
    require(endDate == null || endDate >= startDate) {
      "End date must not precede start date"
    }
    require(closed == null || closed.at >= effectiveFrom) {
      "Effective end must not precede effective start"
    }
  }
}
