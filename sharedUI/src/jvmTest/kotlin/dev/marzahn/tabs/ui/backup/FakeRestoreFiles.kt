package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.BackupRefusal
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.backup.RestoreResult
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Instant

internal class FakeRestoreFiles(private val password: String? = null) : BackupFiles {
  var refusal: BackupRefusal? = null
  val openedFiles = mutableListOf<BackupSource>()
  val restored = mutableListOf<OpenedBackup>()
  val closed = mutableListOf<OpenedBackup>()
  private var pendingRestore = CompletableDeferred<RestoreResult>()

  fun endRestore(result: RestoreResult) {
    pendingRestore.complete(result)
  }

  override suspend fun create(password: String?, to: BackupSink) = error("Not saved here")

  override suspend fun open(from: BackupSource, password: String?): BackupOpenResult {
    openedFiles += from
    val refusal = this.refusal ?: when (password) {
      this.password -> null
      null -> BackupRefusal.NeedsPassword
      else -> BackupRefusal.WrongPassword
    }
    return if (refusal == null) BackupOpenResult.Opened(newBackup()) else BackupOpenResult.Refused(refusal)
  }

  override suspend fun restore(backup: OpenedBackup): RestoreResult {
    restored += backup
    pendingRestore = CompletableDeferred()
    return pendingRestore.await()
  }

  private fun newBackup(): OpenedBackup {
    lateinit var backup: OpenedBackup
    backup = OpenedBackup(
      savedAt = Instant.parse("2026-12-14T12:00:00Z"),
      medicationCount = 3,
      databasePath = "",
      deleteCopy = { closed += backup },
    )
    return backup
  }
}
