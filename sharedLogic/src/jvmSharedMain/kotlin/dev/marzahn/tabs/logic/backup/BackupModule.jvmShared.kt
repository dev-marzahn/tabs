package dev.marzahn.tabs.logic.backup

import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val backupModule: Module = module {
  single<BackupFiles> { StagedBackupFiles(get(), get(), get(), get()) }
}
