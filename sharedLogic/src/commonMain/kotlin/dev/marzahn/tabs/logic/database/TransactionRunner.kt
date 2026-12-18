package dev.marzahn.tabs.logic.database

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

interface TransactionRunner {
  suspend fun <T> runInTransaction(block: suspend () -> T): T
}

class RoomTransactionRunner(
  private val database: TabsDatabase,
) : TransactionRunner {
  override suspend fun <T> runInTransaction(block: suspend () -> T): T =
    database.useWriterConnection { transactor ->
      transactor.immediateTransaction {
        block()
      }
    }
}
