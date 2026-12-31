package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_refill_discard_title
import dev.marzahn.tabs.ui.resources.add_refill_save_failed
import dev.marzahn.tabs.ui.resources.add_refill_title
import dev.marzahn.tabs.ui.resources.stock_count_discard_title
import dev.marzahn.tabs.ui.resources.stock_count_save_failed
import dev.marzahn.tabs.ui.resources.stock_new_count
import dev.marzahn.tabs.ui.resources.stock_set_title
import org.jetbrains.compose.resources.StringResource

internal enum class StockFormTexts(
  val title: StringResource,
  val discardTitle: StringResource,
  val saveFailed: StringResource,
) {
  FirstCount(Res.string.stock_set_title, Res.string.stock_count_discard_title, Res.string.stock_count_save_failed),
  NewCount(Res.string.stock_new_count, Res.string.stock_count_discard_title, Res.string.stock_count_save_failed),
  Refill(Res.string.add_refill_title, Res.string.add_refill_discard_title, Res.string.add_refill_save_failed),
}
