package dev.marzahn.tabs.android.backup

import dev.marzahn.tabs.logic.backup.RestoreFailures
import dev.marzahn.tabs.logic.backup.createBackupStaging
import dev.marzahn.tabs.logic.backup.createRestoreFailures
import dev.marzahn.tabs.ui.backup.BackupDestinations
import dev.marzahn.tabs.ui.backup.BackupFilePicker
import dev.marzahn.tabs.ui.backup.BackupSaveRecords
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module

val backupFilesModule = module {
  single { createBackupStaging(androidContext()) }
  single { createRestoreFailures(androidContext()) } bind RestoreFailures::class
  single { SystemFilePicker(androidContext()) } bind BackupFilePicker::class
  single<BackupSaveRecords> { FileBackupSaveRecords(androidContext().noBackupFilesDir) }
  single<BackupDestinations> { ContentDestinations(androidContext().contentResolver) }
}
