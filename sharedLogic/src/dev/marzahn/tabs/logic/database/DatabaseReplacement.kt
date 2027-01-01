package dev.marzahn.tabs.logic.database

import androidx.room.PooledConnection
import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException

private const val FOREIGN_KEYS_OFF = 0
private const val SYNCHRONOUS_FULL = 2

internal suspend fun TabsDatabase.lastRestoreId(): Int =
  useReaderConnection { it.readPragma("application_id") }

internal suspend fun TabsDatabase.replaceEveryRow(copyPath: String, restoreId: Int, onReplaced: () -> Unit) =
  useWriterConnection { connection ->
    try {
      connection.replaceEveryRow(copyPath, restoreId)
    } catch (failure: SQLiteException) {
      val committed = connection.readPragma("application_id") == restoreId
      if (!committed) throw failure
    }
    onReplaced()
  }

private suspend fun PooledConnection.replaceEveryRow(copyPath: String, restoreId: Int) {
  usePrepared("ATTACH DATABASE ? AS backup") { statement ->
    statement.bindText(1, copyPath)
    statement.step()
  }
  try {
    withPragma("foreign_keys", FOREIGN_KEYS_OFF) {
      withPragma("synchronous", SYNCHRONOUS_FULL) {
        inTransactionRolledBackOnFailure {
          tables().forEach { replaceRowsOf(it) }
          execSQL("PRAGMA main.application_id = $restoreId")
          check(!usePrepared("PRAGMA main.foreign_key_check") { it.step() }) {
            "The backup breaks a foreign key"
          }
        }
      }
    }
  } finally {
    execSQL("DETACH DATABASE backup")
  }
}

private suspend fun PooledConnection.inTransactionRolledBackOnFailure(block: suspend () -> Unit) {
  execSQL("BEGIN IMMEDIATE TRANSACTION")
  var committed = false
  try {
    block()
    execSQL("END TRANSACTION")
    committed = true
  } finally {
    if (!committed) rollBackUnlessSqliteDid()
  }
}

private suspend fun PooledConnection.rollBackUnlessSqliteDid() {
  try {
    execSQL("ROLLBACK TRANSACTION")
  } catch (_: SQLiteException) {
    return
  }
}

private suspend fun PooledConnection.tables(): List<String> =
  texts(
    "SELECT name FROM main.sqlite_master WHERE type = 'table' AND name NOT GLOB 'sqlite_*' AND name NOT GLOB 'room_*'",
  )

private suspend fun PooledConnection.replaceRowsOf(table: String) {
  val columns = texts("SELECT name FROM pragma_table_info('$table', 'main')").joinToString { "`$it`" }
  execSQL("DELETE FROM main.`$table`")
  execSQL("INSERT INTO main.`$table` ($columns) SELECT $columns FROM backup.`$table`")
}

private suspend fun PooledConnection.texts(query: String): List<String> =
  usePrepared(query) { statement ->
    buildList { while (statement.step()) add(statement.getText(0)) }
  }

private suspend fun PooledConnection.readPragma(name: String): Int =
  usePrepared("PRAGMA main.$name") { statement ->
    statement.step()
    statement.getLong(0).toInt()
  }

private suspend fun PooledConnection.withPragma(name: String, value: Int, block: suspend () -> Unit) {
  val before = readPragma(name)
  execSQL("PRAGMA main.$name = $value")
  try {
    block()
  } finally {
    execSQL("PRAGMA main.$name = $before")
  }
}
