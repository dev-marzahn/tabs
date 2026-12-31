package dev.marzahn.tabs.android.di

import dev.marzahn.tabs.android.backup.backupFilesModule
import dev.marzahn.tabs.android.devicebackup.deviceBackupModule
import dev.marzahn.tabs.android.firstrun.firstRunModule
import dev.marzahn.tabs.android.lock.appLockModule
import dev.marzahn.tabs.android.lowstock.lowStockModule
import dev.marzahn.tabs.android.permissions.permissionsModule
import dev.marzahn.tabs.android.reminders.remindersModule
import dev.marzahn.tabs.logic.backup.createBackupStaging
import dev.marzahn.tabs.logic.database.createTabsDatabaseBuilder
import dev.marzahn.tabs.logic.di.logicModule
import dev.marzahn.tabs.ui.di.uiModule
import org.koin.dsl.module

val androidAppModule = module {
  single { ApplicationScope() }
  single { createTabsDatabaseBuilder(get()) }
  single { createBackupStaging(get()) }
  includes(
    logicModule,
    uiModule,
    backupFilesModule,
    deviceBackupModule,
    permissionsModule,
    firstRunModule,
    remindersModule,
    lowStockModule,
    appLockModule,
  )
}
