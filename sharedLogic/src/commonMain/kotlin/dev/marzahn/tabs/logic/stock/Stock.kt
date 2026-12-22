package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.Amount
import kotlin.time.Instant

sealed interface StockLevel {
  data class Left(val quantity: StockQuantity) : StockLevel

  data object NoneLeft : StockLevel

  data class TakenBeyondCount(val excess: StockQuantity) : StockLevel
}

data class Refill(
  val id: Long,
  val quantity: Amount,
  val addedAt: Instant,
)

data class Stock(
  val level: StockLevel,
  val count: StockQuantity,
  val countedAt: Instant,
  val refillsNewestFirst: List<Refill>,
) {
  fun levelAfterRefill(quantity: Amount): StockLevel =
    (level.toBalance() + StockQuantity.of(quantity)).toLevel()

  fun levelWithout(refill: Refill): StockLevel =
    (level.toBalance() - StockQuantity.of(refill.quantity)).toLevel()
}

internal fun stockLevelAfter(
  count: StockQuantity,
  refilled: List<Amount>,
  taken: List<Amount>,
): StockLevel {
  val filled = refilled.map(StockQuantity::of).fold(StockBalance.ZERO + count, StockBalance::plus)
  return taken.map(StockQuantity::of).fold(filled, StockBalance::minus).toLevel()
}

private fun StockLevel.toBalance(): StockBalance =
  when (this) {
    is StockLevel.Left -> StockBalance.ZERO + quantity
    StockLevel.NoneLeft -> StockBalance.ZERO
    is StockLevel.TakenBeyondCount -> StockBalance.ZERO - excess
  }
