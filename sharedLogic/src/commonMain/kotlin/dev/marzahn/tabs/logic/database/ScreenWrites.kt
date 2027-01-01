package dev.marzahn.tabs.logic.database

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

class ScreenWrites(private val database: TransactionRunner, lastRestoreId: Int) : TransactionRunner {
  private val _lastRestoreId = MutableStateFlow(lastRestoreId)
  val lastRestoreId: StateFlow<Int> = _lastRestoreId.asStateFlow()

  @Volatile private var restoreIdOnScreen = lastRestoreId

  fun basedOnScreen() = BasedOnRestore(restoreIdOnScreen)

  suspend fun ensureNotBasedOnReplacedData() {
    currentCoroutineContext()[BasedOnRestore]?.ensureIsLast(lastRestoreId.value)
  }

  override suspend fun <Result> runInTransaction(block: suspend () -> Result): Result {
    val basedOn = currentCoroutineContext()[BasedOnRestore] ?: basedOnScreen()
    return database.runInTransaction {
      basedOn.ensureIsLast(lastRestoreId.value)
      block()
    }
  }

  fun onDataReplaced(restoreId: Int) {
    _lastRestoreId.value = restoreId
  }

  fun onlyRestoredDataIsOnScreen(restoreId: Int) {
    restoreIdOnScreen = restoreId
  }
}
