package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.doses.RemainingDose
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication

private const val LONGEST_FORECAST_DAYS = 3_650

data class LowStock(val medication: Medication, val reason: LowStockReason)

data class WatchedStock(val stock: Stock, val lowReason: LowStockReason?)

sealed interface LowStockReason {
  val level: StockLevel
  val daysLeft: Int?

  data class UsedUp(override val level: StockLevel.UsedUp) : LowStockReason {
    override val daysLeft: Int? get() = null
  }

  data class FewDaysLeft(override val level: StockLevel.Left, override val daysLeft: Int) : LowStockReason

  data class UnderCount(
    override val level: StockLevel.Left,
    override val daysLeft: Int?,
    val count: Amount,
  ) : LowStockReason
}

internal fun Stock.watchedFor(medication: Medication, remainingDoses: Sequence<RemainingDose>): WatchedStock {
  val canRunOut = !medication.isArchived && (medication.isAsNeeded || remainingDoses.any())
  return WatchedStock(this, if (canRunOut) lowReason(remainingDoses) else null)
}

private fun Stock.lowReason(remainingDoses: Sequence<RemainingDose>): LowStockReason? =
  when (val level = level) {
    is StockLevel.UsedUp -> LowStockReason.UsedUp(level)
    is StockLevel.Left -> lowStockSettings.reasonToWarn(level, level.daysCovering(remainingDoses))
  }

private fun LowStockSettings.reasonToWarn(level: StockLevel.Left, daysLeft: Int?): LowStockReason? {
  val count = warningCount
  return when {
    daysLeft != null && daysLeft < warningPeriodDays -> LowStockReason.FewDaysLeft(level, daysLeft)
    count != null && level.isUnder(count) -> LowStockReason.UnderCount(level, daysLeft, count)
    else -> null
  }
}

private fun StockLevel.Left.isUnder(count: Amount): Boolean = (toBalance() - StockQuantity.of(count)).isNegative

private fun StockLevel.Left.daysCovering(remainingDoses: Sequence<RemainingDose>): Int? {
  var balance = toBalance()
  for (dose in remainingDoses.takeWhile { it.daysFromToday <= LONGEST_FORECAST_DAYS }) {
    balance -= StockQuantity.of(dose.amount)
    if (balance.isNegative) return dose.daysFromToday.coerceAtLeast(0)
  }
  return null
}
