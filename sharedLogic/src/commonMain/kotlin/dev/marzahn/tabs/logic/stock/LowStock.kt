package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.doses.RemainingDose
import dev.marzahn.tabs.logic.model.Medication

private const val LONGEST_FORECAST_DAYS = 3_650

data class LowStock(
  val medication: Medication,
  val level: StockLevel,
  val daysLeft: Int?,
)

internal fun lowStockOf(
  medication: Medication,
  stock: Stock,
  remainingDoses: Sequence<RemainingDose>,
): LowStock? {
  val canRunOut = !medication.isArchived && (medication.isAsNeeded || remainingDoses.any())
  if (!canRunOut) return null
  val daysLeft = stock.level.daysCovering(remainingDoses)
  val isLow = stock.level !is StockLevel.Left ||
    stock.isUnderWarningCount ||
    (daysLeft != null && daysLeft < stock.lowStockSettings.warningPeriodDays)
  return if (isLow) LowStock(medication, stock.level, daysLeft) else null
}

private fun StockLevel.daysCovering(remainingDoses: Sequence<RemainingDose>): Int? {
  var balance = toBalance()
  for (dose in remainingDoses.takeWhile { it.daysFromToday <= LONGEST_FORECAST_DAYS }) {
    balance -= StockQuantity.of(dose.amount)
    if (balance.isNegative) return dose.daysFromToday.coerceAtLeast(0)
  }
  return null
}
