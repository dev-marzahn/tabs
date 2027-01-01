package dev.marzahn.tabs.logic.database

import androidx.room.Room
import androidx.sqlite.execSQL
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.left
import dev.marzahn.tabs.logic.stock.quantity
import dev.marzahn.tabs.logic.test.march
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FIRST_VERSION_WITH_STOCK = 4
private const val EXAMPLIN = 1L

class StockMigrationTest {
  private val directory: File = Files.createTempDirectory("tabs-stock-migration-test").toFile()
  private val countedAt = march(16, 9)
  private val refilledAt = march(17, 9)

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun stockFromAnEarlierVersionKeepsItsRefillsAndIntakesAndGetsTheDefaultWarnings() = runBlocking {
    for (version in FIRST_VERSION_WITH_STOCK..<TABS_DATABASE_VERSION) {
      assertEquals(
        Stock(
          level = left("37.5"),
          count = quantity("10.5"),
          countedAt = countedAt,
          refillsNewestFirst = listOf(Refill(id = 5, quantity = Amount.parse("28"), addedAt = refilledAt)),
          lowStockSettings = LowStockSettings(warningPeriodDays = 7, warningCount = null),
        ),
        stockAfterUpdatingFrom(version),
        "From version $version",
      )
    }
  }

  private suspend fun stockAfterUpdatingFrom(version: Int): Stock? {
    val file = File(directory, "tabs-v$version.db")
    createDatabaseOfVersion(version, file) {
      storeMedication(EXAMPLIN, archivedAt = null, StoredSchedule(id = 10, from = march(10, 7), until = null))
      storeTakenIntake(EXAMPLIN, scheduleId = 10, takenAt = march(17, 8))
      execSQL(
        """
        INSERT INTO stocks (id, count, counted_at_epoch_millis, medication_id)
        VALUES (3, '10.5', ${countedAt.toEpochMilliseconds()}, $EXAMPLIN)
        """.trimIndent(),
      )
      execSQL(
        """
        INSERT INTO refills (id, quantity, stock_id, added_at_epoch_millis)
        VALUES (5, '28', 3, ${refilledAt.toEpochMilliseconds()})
        """.trimIndent(),
      )
      execSQL("UPDATE intakes SET stock_id = 3")
    }
    val database = buildTabsDatabase(Room.databaseBuilder<TabsDatabase>(name = file.absolutePath))
    return try {
      database.stockDao().observeForMedication(EXAMPLIN).first()?.toDomain()
    } finally {
      database.close()
    }
  }
}
