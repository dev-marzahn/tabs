package dev.marzahn.tabs.android.devicebackup

import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import dev.marzahn.tabs.logic.backup.DeviceRestoreRecord
import dev.marzahn.tabs.logic.backup.RecordedDeviceRestoreNotice
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val deviceBackupModule = module {
  single<DeviceRestoreRecord> { PreferencesDeviceRestoreRecord(androidContext()) }
  single<DeviceRestoreNotice> { RecordedDeviceRestoreNotice(get(), get()) }
}
