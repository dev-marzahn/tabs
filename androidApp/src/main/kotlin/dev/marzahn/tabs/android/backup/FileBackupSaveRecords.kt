package dev.marzahn.tabs.android.backup

import dev.marzahn.tabs.ui.backup.BackupSaveRecord
import dev.marzahn.tabs.ui.backup.BackupSaveRecords
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class FileBackupSaveRecords(directory: File) : BackupSaveRecords {
  private val file = File(directory, "backup-save.json")
  private val nextFile = File(directory, "backup-save.json.next")

  override fun read(): BackupSaveRecord? = try {
    if (file.exists()) Json.decodeFromString<BackupSaveRecord>(file.readText()) else null
  } catch (_: IOException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

  override fun write(record: BackupSaveRecord): Boolean = try {
    FileOutputStream(nextFile).use {
      it.write(Json.encodeToString(record).encodeToByteArray())
      it.fd.sync()
    }
    nextFile.renameTo(file)
  } catch (_: IOException) {
    false
  }

  override fun clear() {
    nextFile.delete()
    file.delete()
  }
}
