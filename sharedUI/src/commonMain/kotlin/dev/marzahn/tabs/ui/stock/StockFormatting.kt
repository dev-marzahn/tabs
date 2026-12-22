package dev.marzahn.tabs.ui.stock

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatLongDate
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_excess
import dev.marzahn.tabs.ui.resources.stock_left
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

internal fun formatStockQuantity(quantity: StockQuantity, unit: String): String {
  val decimal = quantity.toDecimalString()
  return Amount.parseOrNull(decimal)?.let { formatAmountWithUnit(it, unit) } ?: "$decimal $unit"
}

internal fun pluralUnit(unit: String): String =
  MedicationForm.entries.firstOrNull { it.defaultUnit.equals(unit, ignoreCase = true) }?.pluralUnit ?: unit

@Composable
internal fun formatStockLeft(level: StockLevel, unit: String, wording: StockWording = StockWording.Shown): String {
  val quantity = (level as? StockLevel.Left)?.quantity ?: return stringResource(wording.noneLeft)
  return stringResource(Res.string.stock_left, formatStockQuantity(quantity, unit))
}

@Composable
internal fun formatStockExcess(level: StockLevel.TakenBeyondCount, unit: String): String =
  stringResource(Res.string.stock_excess, formatStockQuantity(level.excess, unit))

@Composable
internal fun formatStockLevel(level: StockLevel, wording: StockWording, unit: String): String {
  val left = formatStockLeft(level, unit, wording)
  if (level !is StockLevel.TakenBeyondCount) return left
  return stringResource(wording.withExcess, left, formatStockExcess(level, unit))
}

@Composable
internal fun formatCounted(
  count: StockQuantity,
  unit: String,
  countedAt: LocalDateTime,
  is24Hour: Boolean,
  wording: StockWording = StockWording.Shown,
): String {
  val time = formatClockTime(countedAt.time, is24Hour)
  val date = when (wording) {
    StockWording.Shown -> formatShortDate(countedAt.date)
    StockWording.Spoken -> formatLongDate(countedAt.date)
  }
  if (count == StockQuantity.ZERO) return stringResource(wording.countedNone, date, time)
  return stringResource(wording.counted, formatStockQuantity(count, unit), date, time)
}
