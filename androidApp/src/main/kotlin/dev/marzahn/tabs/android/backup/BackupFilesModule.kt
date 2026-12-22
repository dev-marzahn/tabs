package dev.marzahn.tabs.android.backup

import dev.marzahn.tabs.logic.backup.createBackupStaging
import dev.marzahn.tabs.ui.backup.BackupFilePicker
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module

val backupFilesModule = module {
  single { createBackupStaging(androidContext()) }
  single { SystemFilePicker(androidContext()) } bind BackupFilePicker::class
}
