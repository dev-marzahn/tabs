package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_counted
import dev.marzahn.tabs.ui.resources.stock_counted_none
import dev.marzahn.tabs.ui.resources.stock_counted_none_spoken
import dev.marzahn.tabs.ui.resources.stock_counted_spoken
import dev.marzahn.tabs.ui.resources.stock_level_with_excess
import dev.marzahn.tabs.ui.resources.stock_level_with_excess_spoken
import dev.marzahn.tabs.ui.resources.stock_none_left
import dev.marzahn.tabs.ui.resources.stock_none_left_spoken
import org.jetbrains.compose.resources.StringResource

internal enum class StockWording(
  val noneLeft: StringResource,
  val withExcess: StringResource,
  val counted: StringResource,
  val countedNone: StringResource,
) {
  Shown(
    noneLeft = Res.string.stock_none_left,
    withExcess = Res.string.stock_level_with_excess,
    counted = Res.string.stock_counted,
    countedNone = Res.string.stock_counted_none,
  ),
  Spoken(
    noneLeft = Res.string.stock_none_left_spoken,
    withExcess = Res.string.stock_level_with_excess_spoken,
    counted = Res.string.stock_counted_spoken,
    countedNone = Res.string.stock_counted_none_spoken,
  ),
}
