package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.Amount

data class LowStockSettings(
  val warningPeriodDays: Int = DEFAULT_WARNING_PERIOD_DAYS,
  val warningCount: Amount? = null,
) {
  init {
    require(warningPeriodDays in allowedWarningPeriodDays) { "Warning period must be 1 to 90 days" }
  }

  companion object {
    private const val DEFAULT_WARNING_PERIOD_DAYS = 7
    val allowedWarningPeriodDays = 1..90
  }
}
