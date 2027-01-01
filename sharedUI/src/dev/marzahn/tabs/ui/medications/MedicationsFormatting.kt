package dev.marzahn.tabs.ui.medications

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.common.shortWeekdayRes
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.medications_archived_on
import dev.marzahn.tabs.ui.resources.medications_as_needed
import dev.marzahn.tabs.ui.resources.medications_row_spoken
import dev.marzahn.tabs.ui.resources.medications_row_with_stock_spoken
import dev.marzahn.tabs.ui.resources.medications_schedule_amount_at_times
import dev.marzahn.tabs.ui.resources.medications_schedule_every_day
import dev.marzahn.tabs.ui.resources.medications_schedule_every_n_days
import dev.marzahn.tabs.ui.resources.medications_schedule_list_separator
import dev.marzahn.tabs.ui.resources.medications_schedule_pair
import dev.marzahn.tabs.ui.resources.medications_schedule_summary
import dev.marzahn.tabs.ui.resources.stock_level_running_low_spoken
import dev.marzahn.tabs.ui.stock.StockWording
import dev.marzahn.tabs.ui.stock.formatStockLevel
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun summarizeScheduleTimes(
  schedule: Schedule,
  unit: String,
  is24Hour: Boolean,
): ScheduleTimesSummary {
  val sorted = schedule.times.sortedBy { it.time }
  val distinctAmounts = sorted.map { it.amount }.distinct()
  return if (distinctAmounts.size == 1) {
    ScheduleTimesSummary.UniformAmount(
      amountText = formatAmountWithUnit(distinctAmounts.first(), unit),
      times = sorted.map { formatClockTime(it.time, is24Hour) },
    )
  } else {
    ScheduleTimesSummary.PerTimeAmounts(
      entries = sorted.map {
        formatAmountWithUnit(it.amount, unit) to formatClockTime(it.time, is24Hour)
      },
    )
  }
}

internal fun formatScheduleSummary(
  schedule: ActiveMedicationSchedule,
  unit: String,
  is24Hour: Boolean,
  strings: ScheduleSummaryStrings,
): String = when (schedule) {
  ActiveMedicationSchedule.AsNeeded -> strings.asNeeded
  is ActiveMedicationSchedule.Scheduled -> {
    val timesText = when (val summary = summarizeScheduleTimes(schedule.schedule, unit, is24Hour)) {
      is ScheduleTimesSummary.UniformAmount -> strings.amountAtTimes(
        summary.amountText,
        joinNaturalList(summary.times, strings),
      )
      is ScheduleTimesSummary.PerTimeAmounts -> joinNaturalList(
        summary.entries.map { (amountText, timeText) ->
          strings.amountAtTimes(amountText, timeText)
        },
        strings,
      )
    }
    val dayPatternText = when (val pattern = schedule.schedule.dayPattern) {
      DayPattern.Daily -> strings.everyDay
      is DayPattern.Weekdays -> DayOfWeek.entries
        .filter { it in pattern.days }
        .joinToString(strings.listSeparator) { strings.weekdayShort(it) }
      is DayPattern.EveryNDays -> strings.everyNDays(pattern.intervalDays)
    }
    strings.summary(timesText, dayPatternText)
  }
}

@Composable
internal fun formatScheduleSummary(
  item: ActiveMedicationItem,
  is24Hour: Boolean,
  summaryRes: StringResource = Res.string.medications_schedule_summary,
): String {
  val dayPattern = (item.schedule as? ActiveMedicationSchedule.Scheduled)?.schedule?.dayPattern
  val everyNDaysText = if (dayPattern is DayPattern.EveryNDays) {
    countStringResource(
      dayPattern.intervalDays,
      one = Res.string.medications_schedule_every_day,
      more = Res.string.medications_schedule_every_n_days,
    )
  } else {
    ""
  }
  val weekdayLabels = if (dayPattern is DayPattern.Weekdays) {
    DayOfWeek.entries.filter { it in dayPattern.days }.associateWith { stringResource(shortWeekdayRes(it)) }
  } else {
    emptyMap()
  }
  val pairTemplate = stringResource(Res.string.medications_schedule_pair, "%1", "%2")
  val amountAtTimesTemplate = stringResource(Res.string.medications_schedule_amount_at_times, "%1", "%2")
  val summaryTemplate = stringResource(summaryRes, "%1", "%2")
  val strings = ScheduleSummaryStrings(
    asNeeded = stringResource(Res.string.medications_as_needed),
    everyDay = stringResource(Res.string.medications_schedule_every_day),
    everyNDays = { everyNDaysText },
    weekdayShort = { weekdayLabels.getValue(it) },
    listSeparator = stringResource(Res.string.medications_schedule_list_separator),
    pair = { first, second -> pairTemplate.replace("%1", first).replace("%2", second) },
    amountAtTimes = { amount, times -> amountAtTimesTemplate.replace("%1", amount).replace("%2", times) },
    summary = { times, pattern -> summaryTemplate.replace("%1", times).replace("%2", pattern) },
  )
  return formatScheduleSummary(
    schedule = item.schedule,
    unit = item.medication.unit,
    is24Hour = is24Hour,
    strings = strings,
  )
}

@Composable
internal fun formatSpokenRow(item: MedicationItem, subtitle: String): String {
  val label = item.medication.displayLabel()
  val level = item.stockLevel?.let { formatStockLevel(it, StockWording.Spoken, item.medication.unit) }
    ?: return stringResource(Res.string.medications_row_spoken, label, subtitle)
  val stock = if (item.isStockLow) stringResource(Res.string.stock_level_running_low_spoken, level) else level
  return stringResource(Res.string.medications_row_with_stock_spoken, label, subtitle, stock)
}

@Composable
internal fun formatArchivedDate(date: LocalDate): String = stringResource(
  Res.string.medications_archived_on,
  formatShortDate(date),
)

private fun joinNaturalList(
  items: List<String>,
  strings: ScheduleSummaryStrings,
): String = when (items.size) {
  0 -> ""
  1 -> items.first()
  2 -> strings.pair(items[0], items[1])
  else -> strings.pair(items.dropLast(1).joinToString(strings.listSeparator), items.last())
}
