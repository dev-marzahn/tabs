package dev.marzahn.tabs.android.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.ui.backup.BackupDestination
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WRITE_AND_TRUNCATE = "wt"

class ContentDestination(
  private val resolver: ContentResolver,
  private val place: Uri,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupDestination {
  @Volatile
  override var hasBegunWriting = false
    private set

  override val sink = BackupSink {
    checkNotNull(resolver.openOutputStream(place, WRITE_AND_TRUNCATE)).also { hasBegunWriting = true }
  }

  override suspend fun sizeInBytes(): Long? = askPlace {
    resolver.query(place, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { row ->
      if (row.moveToFirst() && !row.isNull(0)) row.getLong(0) else null
    }
  }

  override suspend fun delete(): Boolean = askPlace { DocumentsContract.deleteDocument(resolver, place) } ?: false

  @Suppress("TooGenericExceptionCaught")
  private suspend fun <Answer> askPlace(question: () -> Answer?): Answer? = withContext(dispatcher) {
    try {
      question()
    } catch (_: Exception) {
      null
    }
  }
}
