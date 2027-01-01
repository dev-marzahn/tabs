package dev.marzahn.tabs.logic.backup

import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import androidx.sqlite.execSQL
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.RefillEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.stock.StockQuantity
import kotlinx.coroutines.CancellationException
import java.io.IOException

private const val SQLITE_IOERR = 10
private const val SQLITE_FULL = 13
private const val SQLITE_CANTOPEN = 14
private val storageErrorCodes = setOf(SQLITE_IOERR, SQLITE_FULL, SQLITE_CANTOPEN)
private val errorCodeInMessage = Regex("""Error code: (\d+)""")

internal suspend fun TabsDatabase.copyInto(path: String) {
  useWriterConnection { connection ->
    connection.usePrepared("VACUUM INTO ?") { statement ->
      statement.bindText(1, path)
      statement.step()
    }
  }
}

internal suspend fun migrateAndCountMedications(
  path: String,
  expectedVersion: Int,
  openDatabase: (path: String) -> TabsDatabase,
): Int =
  try {
    if (!isIntactCopy(path, expectedVersion)) refuse(BackupRefusal.Damaged)
    val database = openDatabase(path)
    try {
      database.migrate()
      database.decodeEveryRecordAndCountMedications()
    } finally {
      database.close()
    }
  } catch (failure: SQLiteException) {
    if (failure.isAboutStorage()) throw failure
    refuse(BackupRefusal.Damaged)
  }

private fun isIntactCopy(path: String, expectedVersion: Int): Boolean =
  BundledSQLiteDriver().open(path, SQLITE_OPEN_READONLY).use { connection ->
    connection.execSQL("PRAGMA trusted_schema = OFF")
    connection.firstText("PRAGMA integrity_check") == "ok" &&
      connection.firstText("PRAGMA user_version") == expectedVersion.toString() &&
      connection.hasNoRows("SELECT 1 FROM sqlite_master WHERE type IN ('trigger', 'view')") &&
      connection.hasNoRows("PRAGMA foreign_key_check")
  }

private fun SQLiteConnection.firstText(sql: String): String? =
  prepare(sql).use { if (it.step()) it.getText(0) else null }

private fun SQLiteConnection.hasNoRows(sql: String): Boolean = prepare(sql).use { !it.step() }

private fun SQLiteException.isAboutStorage(): Boolean =
  errorCodeInMessage.find(message.orEmpty())?.let { it.groupValues[1].toInt() } in storageErrorCodes

private suspend fun TabsDatabase.migrate() {
  try {
    useWriterConnection { }
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: IllegalStateException) {
    if (failure.isCausedByFileAccess()) throw failure
    refuse(BackupRefusal.Damaged)
  }
}

private fun Throwable.isCausedByFileAccess(): Boolean = generateSequence(this) { it.cause }.any { it is IOException }

private suspend fun TabsDatabase.decodeEveryRecordAndCountMedications(): Int =
  try {
    val pages = recordPageDao()
    decodeEveryPage(pages::schedulesAfter, ScheduleWithTimes::toDomain) { it.schedule.id }
    decodeEveryPage(pages::intakesAfter, IntakeEntity::toDomain) { it.id }
    decodeEveryPage(pages::stocksAfter, ::decodeStock) { it.id }
    decodeEveryPage(pages::refillsAfter, RefillEntity::toDomain) { it.id }
    decodeEveryPage(pages::medicationsAfter, MedicationEntity::toDomain) { it.id }
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (_: IllegalStateException) {
    refuse(BackupRefusal.Damaged)
  } catch (_: IllegalArgumentException) {
    refuse(BackupRefusal.Damaged)
  }

private fun decodeStock(stock: StockEntity) {
  StockQuantity.parse(stock.count)
  stock.lowStock.toDomain()
}

private suspend fun <Row> decodeEveryPage(
  rowsAfter: suspend (id: Long) -> List<Row>,
  decode: (Row) -> Unit,
  idOf: (Row) -> Long,
): Int {
  var count = 0
  var rows = rowsAfter(Long.MIN_VALUE)
  while (rows.isNotEmpty()) {
    rows.forEach(decode)
    count += rows.size
    rows = rowsAfter(idOf(rows.last()))
  }
  return count
}
