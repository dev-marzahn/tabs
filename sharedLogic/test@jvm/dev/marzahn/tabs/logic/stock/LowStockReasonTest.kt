package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

class LowStockReasonTest {
  @Test
  fun aCountIsWhatWarnsOnlyWhileStockLastsTheWarningPeriod() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    assertEquals(LowStockReason.UnderCount(left("9"), 9, amount("10")), reasonUnderTen(examplin, quantity("9")))
    assertEquals(LowStockReason.FewDaysLeft(left("6"), 6), reasonUnderTen(examplin, quantity("6")))
    assertEquals(LowStockReason.UsedUp(StockLevel.NoneLeft), reasonUnderTen(examplin, StockQuantity.ZERO))
  }

  private suspend fun LogicFixture.reasonUnderTen(
    examplin: ScheduledMedication,
    count: StockQuantity,
  ): LowStockReason {
    stocks.setCount(examplin.medicationId, count)
    warnUnder("10", examplin.medicationId)
    return lowStocks.observe().first().single().reason
  }
}
