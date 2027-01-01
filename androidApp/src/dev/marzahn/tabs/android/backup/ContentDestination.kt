package dev.marzahn.tabs.android.backup

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.ui.backup.BackupDestination
import dev.marzahn.tabs.ui.backup.BackupDestinations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WRITE_AND_TRUNCATE = "wt"
private const val READ_AND_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

class ContentDestinations(private val resolver: ContentResolver) : BackupDestinations {
  override fun at(place: String) = ContentDestination(resolver, place.toUri())

  override fun releaseAllAccess() = resolver.persistedUriPermissions.forEach {
    resolver.releasePersistableUriPermission(it.uri, READ_AND_WRITE)
  }
}

class ContentDestination(
  private val resolver: ContentResolver,
  private val uri: Uri,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupDestination {
  override val place = uri.toString()

  override fun sink(onOpened: () -> Unit) = BackupSink {
    val stream = checkNotNull(resolver.openOutputStream(uri, WRITE_AND_TRUNCATE))
    runCatching(onOpened).onFailure { stream.close() }.getOrThrow()
    stream
  }

  override suspend fun keepAccess() {
    askPlace { resolver.takePersistableUriPermission(uri, READ_AND_WRITE) }
  }

  override suspend fun releaseAccess() {
    askPlace { resolver.releasePersistableUriPermission(uri, READ_AND_WRITE) }
  }

  override suspend fun sizeInBytes(): Long? = askPlace {
    resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { row ->
      if (row.moveToFirst() && !row.isNull(0)) row.getLong(0) else null
    }
  }

  override suspend fun delete(): Boolean = askPlace { DocumentsContract.deleteDocument(resolver, uri) } ?: false

  @Suppress("TooGenericExceptionCaught")
  private suspend fun <Answer> askPlace(question: () -> Answer?): Answer? = withContext(dispatcher) {
    try {
      question()
    } catch (_: Exception) {
      null
    }
  }
}
