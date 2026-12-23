package dev.marzahn.tabs.logic.backup

import android.content.Context
import androidx.room.Room
import dev.marzahn.tabs.logic.database.TabsDatabase
import java.io.File

fun createBackupStaging(context: Context): BackupStaging =
  BackupStaging(File(context.noBackupFilesDir, "backup-files")) { path ->
    Room.databaseBuilder<TabsDatabase>(context.applicationContext, path)
  }

fun createRestoreFailures(context: Context): FileRestoreFailures = FileRestoreFailures(context.noBackupFilesDir)
