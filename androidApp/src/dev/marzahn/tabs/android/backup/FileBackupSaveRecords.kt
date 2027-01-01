package dev.marzahn.tabs.android.backup

import dev.marzahn.tabs.android.DurableFile
import dev.marzahn.tabs.ui.backup.BackupSaveRecord
import dev.marzahn.tabs.ui.backup.BackupSaveRecords
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

class FileBackupSaveRecords(directory: File) : BackupSaveRecords {
  private val file = DurableFile(directory, "backup-save.json")

  override fun read(): BackupSaveRecord? = try {
    file.readTextIfThere()?.let { Json.decodeFromString<BackupSaveRecord>(it) }
  } catch (_: IOException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

  override fun write(record: BackupSaveRecord): Boolean = file.replaceText(Json.encodeToString(record))

  override fun clear() = file.delete()
}
