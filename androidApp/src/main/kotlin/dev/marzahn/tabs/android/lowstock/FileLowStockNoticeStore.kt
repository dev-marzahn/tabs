package dev.marzahn.tabs.android.lowstock

import android.util.Log
import dev.marzahn.tabs.android.DurableFile
import dev.marzahn.tabs.logic.stock.LowStockNotice
import dev.marzahn.tabs.logic.stock.LowStockNoticeStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class FileLowStockNoticeStore(
  directory: File,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val onUnreadable: () -> Unit = { Log.w("LowStockNoticeStore", "The low stock state could not be read") },
) : LowStockNoticeStore {
  private val file = DurableFile(directory, "low-stock-notification.json")

  override suspend fun read(): LowStockNotice = withContext(dispatcher) {
    file.readTextIfThere()?.let(::decodeOrNull) ?: LowStockNotice()
  }

  override suspend fun write(notice: LowStockNotice) = withContext(dispatcher) {
    check(file.replaceText(Json.encodeToString(notice))) { "The low stock state could not be saved" }
  }

  private fun decodeOrNull(text: String): LowStockNotice? = try {
    Json.decodeFromString(text)
  } catch (_: IllegalArgumentException) {
    onUnreadable()
    null
  }
}
