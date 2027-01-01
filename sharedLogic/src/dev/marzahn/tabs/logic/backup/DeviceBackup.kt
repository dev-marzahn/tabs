package dev.marzahn.tabs.logic.backup

import java.io.File

class DeviceBackup internal constructor(
  private val backups: StagedBackupFiles,
  private val restores: DeviceRestoreRecord,
) {
  suspend fun writeTo(file: File) = backups.create(password = null, to = BackupSink(file::outputStream))

  suspend fun restoreFrom(file: File): RestoreResult =
    when (val opening = backups.open(from = BackupSource(file::inputStream), password = null)) {
      is BackupOpenResult.Refused -> RestoreResult.NothingRestored
      is BackupOpenResult.Opened -> opening.backup.use { restore(it) }
    }

  private suspend fun restore(backup: OpenedBackup): RestoreResult =
    backups.restore(backup, PassedDoses.NeverRemindedOf) { restoreId ->
      if (backup.medicationCount > 0) restores.save(DeviceRestore(restoreId, backup.savedAt))
    }
}
