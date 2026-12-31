package dev.marzahn.tabs.logic.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.stockLevelAfter
import kotlin.time.Instant

@Entity(
  tableName = "stocks",
  foreignKeys = [ForeignKey(MedicationEntity::class, ["id"], ["medication_id"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("medication_id", unique = true)],
)
data class StockEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val count: String,
  @ColumnInfo(name = "counted_at_epoch_millis")
  val countedAtEpochMillis: Long,
  @Embedded
  val lowStock: LowStockColumns,
  @ColumnInfo(name = "medication_id")
  val medicationId: Long,
)

data class LowStockColumns(
  @ColumnInfo(name = "warning_period_days", defaultValue = "7")
  val warningPeriodDays: Int,
  @ColumnInfo(name = "warning_count")
  val warningCount: String?,
)

@Entity(
  tableName = "refills",
  indices = [Index("stock_id")],
  foreignKeys = [ForeignKey(StockEntity::class, ["id"], ["stock_id"], onDelete = ForeignKey.CASCADE)],
)
data class RefillEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val quantity: String,
  @ColumnInfo(name = "stock_id")
  val stockId: Long,
  @ColumnInfo(name = "added_at_epoch_millis")
  val addedAtEpochMillis: Long,
)

data class StockWithChanges(
  @Embedded
  val stock: StockEntity,
  @Relation(parentColumn = "id", entityColumn = "stock_id")
  val refills: List<RefillEntity>,
  @Relation(
    entity = IntakeEntity::class,
    parentColumn = "id",
    entityColumn = "stock_id",
    projection = ["amount"],
  )
  val takenAmounts: List<String>,
)

internal fun StockWithChanges.toDomain(): Stock {
  val count = StockQuantity.parse(stock.count)
  val refillsNewestFirst = refills.sortedByDescending { it.id }.map { it.toDomain() }
  return Stock(
    level = stockLevelAfter(
      count = count,
      refilled = refillsNewestFirst.map { it.quantity },
      taken = takenAmounts.map(Amount::parse),
    ),
    count = count,
    countedAt = Instant.fromEpochMilliseconds(stock.countedAtEpochMillis),
    refillsNewestFirst = refillsNewestFirst,
    lowStockSettings = stock.lowStock.toDomain(),
  )
}

internal fun LowStockColumns.toDomain(): LowStockSettings =
  LowStockSettings(warningPeriodDays = warningPeriodDays, warningCount = warningCount?.let(Amount::parse))

internal fun LowStockSettings.toColumns(): LowStockColumns =
  LowStockColumns(warningPeriodDays = warningPeriodDays, warningCount = warningCount?.toDecimalString())

internal fun RefillEntity.toDomain(): Refill =
  Refill(
    id = id,
    quantity = Amount.parse(quantity),
    addedAt = Instant.fromEpochMilliseconds(addedAtEpochMillis),
  )
