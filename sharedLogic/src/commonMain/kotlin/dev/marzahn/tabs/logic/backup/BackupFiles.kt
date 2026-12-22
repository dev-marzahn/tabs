package dev.marzahn.tabs.logic.backup

import kotlin.time.Instant

interface BackupFiles {
  suspend fun create(password: String?, to: BackupSink)

  suspend fun open(from: BackupSource, password: String?): BackupOpenResult

  suspend fun restore(backup: OpenedBackup): RestoreResult
}

expect interface BackupSink

expect interface BackupSource

class BackupNotSavedException : Exception("No backup was saved")

sealed interface BackupOpenResult {
  data class Opened(val backup: OpenedBackup) : BackupOpenResult

  data class Refused(val reason: BackupRefusal) : BackupOpenResult
}

enum class BackupRefusal {
  CouldNotBeOpened,
  NotATabsBackup,
  Damaged,
  FromNewerTabs,
  NeedsPassword,
  WrongPassword,
}

enum class RestoreResult { Restored, RestoredWithoutReminders, NothingRestored }

class OpenedBackup(
  val savedAt: Instant,
  val medicationCount: Int,
  internal val databasePath: String,
  private val deleteCopy: () -> Unit,
) : AutoCloseable {
  override fun close() = deleteCopy()
}

internal class BackupRefusedException(val reason: BackupRefusal) : Exception("Backup refused: $reason")

internal fun refuse(reason: BackupRefusal): Nothing = throw BackupRefusedException(reason)
