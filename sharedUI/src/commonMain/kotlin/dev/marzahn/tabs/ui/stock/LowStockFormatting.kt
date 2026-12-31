package dev.marzahn.tabs.ui.stock

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.englishTextForCount
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.low_stock_warning_count
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_more
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_more_or_count
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_one
import dev.marzahn.tabs.ui.resources.low_stock_warning_days_one_or_count
import dev.marzahn.tabs.ui.resources.low_stock_warning_none_left
import dev.marzahn.tabs.ui.resources.stock_enough_but_under_count
import dev.marzahn.tabs.ui.resources.stock_under_count
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun formatWhatIsLeft(lowStock: LowStock, wording: LowStockWording): String {
  val (medication, reason) = lowStock
  return reason.daysLeft?.let { formatDaysLeft(it, wording) }
    ?: formatStockLeft(reason.level, medication.unit, wording.level)
}

@Composable
internal fun formatRunningLow(reason: LowStockReason, unit: String, wording: LowStockWording): String {
  val because = when (reason) {
    is LowStockReason.UsedUp -> return stringResource(wording.runningLow)
    is LowStockReason.FewDaysLeft -> formatDaysLeft(reason.daysLeft, LowStockWording.Spoken)
    is LowStockReason.UnderCount -> formatUnderCount(reason, unit)
  }
  return stringResource(wording.runningLowBecause, because)
}

@Composable
internal fun formatLowStockSettings(settings: LowStockSettings, medication: Medication): String {
  val count = settings.warningCount?.let { formatAmountWithUnit(it, medication.unit) }
  return when {
    !medication.isAsNeeded -> formatWarningPeriod(settings.warningPeriodDays, orUnderCount = count)
    count == null -> stringResource(Res.string.low_stock_warning_none_left)
    else -> stringResource(Res.string.low_stock_warning_count, count)
  }
}

@Composable
private fun formatWarningPeriod(days: Int, orUnderCount: String?): String {
  if (orUnderCount == null) {
    return countStringResource(days, Res.string.low_stock_warning_days_one, Res.string.low_stock_warning_days_more)
  }
  val daysOrCount = englishTextForCount(
    days,
    Res.string.low_stock_warning_days_one_or_count,
    Res.string.low_stock_warning_days_more_or_count,
  )
  return stringResource(daysOrCount, days, orUnderCount)
}

@Composable
private fun formatDaysLeft(days: Int, wording: LowStockWording): String =
  if (days == 0) {
    stringResource(wording.notEnoughForToday)
  } else {
    countStringResource(days, wording.enoughForOneDay, wording.enoughForMoreDays)
  }

@Composable
private fun formatUnderCount(reason: LowStockReason.UnderCount, unit: String): String {
  val count = formatAmountWithUnit(reason.count, unit)
  val daysLeft = reason.daysLeft ?: return stringResource(Res.string.stock_under_count, count)
  val enoughFor = formatDaysLeft(daysLeft, LowStockWording.Spoken)
  return stringResource(Res.string.stock_enough_but_under_count, enoughFor, count)
}
