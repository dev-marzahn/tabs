package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_enough_for_more
import dev.marzahn.tabs.ui.resources.stock_enough_for_more_spoken
import dev.marzahn.tabs.ui.resources.stock_enough_for_one
import dev.marzahn.tabs.ui.resources.stock_enough_for_one_spoken
import dev.marzahn.tabs.ui.resources.stock_not_enough_for_today
import dev.marzahn.tabs.ui.resources.stock_not_enough_for_today_spoken
import dev.marzahn.tabs.ui.resources.stock_running_low
import dev.marzahn.tabs.ui.resources.stock_running_low_because
import dev.marzahn.tabs.ui.resources.stock_running_low_because_spoken
import dev.marzahn.tabs.ui.resources.stock_running_low_spoken
import org.jetbrains.compose.resources.StringResource

internal enum class LowStockWording(
  val level: StockWording,
  val notEnoughForToday: StringResource,
  val enoughForOneDay: StringResource,
  val enoughForMoreDays: StringResource,
  val runningLow: StringResource,
  val runningLowBecause: StringResource,
) {
  Shown(
    level = StockWording.Shown,
    notEnoughForToday = Res.string.stock_not_enough_for_today,
    enoughForOneDay = Res.string.stock_enough_for_one,
    enoughForMoreDays = Res.string.stock_enough_for_more,
    runningLow = Res.string.stock_running_low,
    runningLowBecause = Res.string.stock_running_low_because,
  ),
  Spoken(
    level = StockWording.Spoken,
    notEnoughForToday = Res.string.stock_not_enough_for_today_spoken,
    enoughForOneDay = Res.string.stock_enough_for_one_spoken,
    enoughForMoreDays = Res.string.stock_enough_for_more_spoken,
    runningLow = Res.string.stock_running_low_spoken,
    runningLowBecause = Res.string.stock_running_low_because_spoken,
  ),
}
