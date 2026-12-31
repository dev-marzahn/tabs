package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.backup.RestoreGate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

interface LowStockNoticeStore {
  suspend fun read(): LowStockNotice
  suspend fun write(notice: LowStockNotice)
}

class LowStockNotices(
  private val store: LowStockNoticeStore,
  private val restores: RestoreGate,
) {
  private val _isShown = MutableStateFlow(false)
  val isShown: StateFlow<Boolean> = _isShown.asStateFlow()

  suspend fun change(
    change: suspend (LowStockNotice) -> LowStockNotice,
    onceStored: (before: LowStockNotice, after: LowStockNotice) -> Unit,
  ) = withContext(NonCancellable) {
    restores.whileNoneRuns { lastRestoreId ->
      val before = store.read().inDataOf(lastRestoreId)
      val after = change(before)
      if (after != before) store.write(after)
      _isShown.value = after.shown != null
      onceStored(before, after)
    }
  }
}
