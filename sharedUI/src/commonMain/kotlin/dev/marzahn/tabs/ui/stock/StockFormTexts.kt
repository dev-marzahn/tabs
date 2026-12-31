package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_discard_body
import dev.marzahn.tabs.ui.resources.add_refill_discard_title
import dev.marzahn.tabs.ui.resources.add_refill_save_failed
import dev.marzahn.tabs.ui.resources.add_refill_title
import dev.marzahn.tabs.ui.resources.edit_medication_discard_body
import dev.marzahn.tabs.ui.resources.edit_medication_discard_title
import dev.marzahn.tabs.ui.resources.low_stock_warning_save_failed
import dev.marzahn.tabs.ui.resources.low_stock_warning_title
import dev.marzahn.tabs.ui.resources.stock_count_discard_title
import dev.marzahn.tabs.ui.resources.stock_count_save_failed
import dev.marzahn.tabs.ui.resources.stock_new_count
import dev.marzahn.tabs.ui.resources.stock_set_title
import org.jetbrains.compose.resources.StringResource

internal enum class StockFormTexts(
  val title: StringResource,
  val saveFailed: StringResource,
  val discardTitle: StringResource,
  val discardBody: StringResource = Res.string.add_medication_discard_body,
) {
  FirstCount(Res.string.stock_set_title, Res.string.stock_count_save_failed, Res.string.stock_count_discard_title),
  NewCount(Res.string.stock_new_count, Res.string.stock_count_save_failed, Res.string.stock_count_discard_title),
  Refill(Res.string.add_refill_title, Res.string.add_refill_save_failed, Res.string.add_refill_discard_title),
  LowStockWarning(
    title = Res.string.low_stock_warning_title,
    saveFailed = Res.string.low_stock_warning_save_failed,
    discardTitle = Res.string.edit_medication_discard_title,
    discardBody = Res.string.edit_medication_discard_body,
  ),
}
