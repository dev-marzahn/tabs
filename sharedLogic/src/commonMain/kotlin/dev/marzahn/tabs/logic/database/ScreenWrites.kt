package dev.marzahn.tabs.logic.database

import kotlinx.coroutines.CancellationException
import kotlin.concurrent.Volatile

class ReplacedDataException : CancellationException("The data this was based on has been replaced")

class ScreenWrites(private val database: TransactionRunner) : TransactionRunner {
  @Volatile private var replacementsDone = 0

  @Volatile private var replacementsOnScreen = 0

  override suspend fun <Result> runInTransaction(block: suspend () -> Result): Result {
    val basedOn = replacementsOnScreen
    return database.runInTransaction {
      if (basedOn != replacementsDone) throw ReplacedDataException()
      block()
    }
  }

  internal fun onDataReplaced() {
    replacementsDone += 1
  }

  fun onlyRestoredDataIsOnScreen() {
    replacementsOnScreen = replacementsDone
  }
}
