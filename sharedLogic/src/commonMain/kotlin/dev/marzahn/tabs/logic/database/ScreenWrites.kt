package dev.marzahn.tabs.logic.database

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

class ReplacedDataException : CancellationException("The data this was based on has been replaced")

class ScreenWrites(private val database: TransactionRunner, lastRestoreId: Int) : TransactionRunner {
  private val _lastRestoreId = MutableStateFlow(lastRestoreId)
  val lastRestoreId: StateFlow<Int> = _lastRestoreId.asStateFlow()

  @Volatile private var restoreIdOnScreen = lastRestoreId

  override suspend fun <Result> runInTransaction(block: suspend () -> Result): Result {
    val basedOn = restoreIdOnScreen
    return database.runInTransaction {
      if (basedOn != lastRestoreId.value) throw ReplacedDataException()
      block()
    }
  }

  internal fun onDataReplaced(restoreId: Int) {
    _lastRestoreId.value = restoreId
  }

  fun onlyRestoredDataIsOnScreen(restoreId: Int) {
    restoreIdOnScreen = restoreId
  }
}
