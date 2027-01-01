package dev.marzahn.tabs.logic.backup

import androidx.room.RoomDatabase
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import java.io.File
import java.util.UUID

class BackupStaging internal constructor(
  private val directory: File,
  private val databaseBuilder: (path: String) -> RoomDatabase.Builder<TabsDatabase>,
) {
  fun deleteLeftovers() {
    directory.deleteRecursively()
  }

  internal fun newCopy(): StagedCopy = StagedCopy(File(directory, UUID.randomUUID().toString()))

  internal fun openDatabase(path: String): TabsDatabase = buildTabsDatabase(databaseBuilder(path))
}

internal class StagedCopy(private val directory: File) {
  val pickedFile = File(directory, "picked")
  val database = File(directory, "tabs.db")

  fun createDirectory() {
    directory.mkdirs()
  }

  fun delete() {
    directory.deleteRecursively()
  }
}
