package dev.marzahn.tabs.logic.backup

import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val backupModule: Module = module {
  single { StagedBackupFiles(get(), get(), get(), get(), get(), get()) } bind BackupFiles::class
  single { DeviceBackup(get(), get()) }
}
