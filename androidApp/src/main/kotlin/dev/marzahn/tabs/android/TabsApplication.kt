package dev.marzahn.tabs.android

import android.app.Application
import dev.marzahn.tabs.android.devicebackup.deviceBackupRecords
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.reminders.ReminderNotifier
import dev.marzahn.tabs.logic.backup.BackupStaging
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TabsApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    val koin = startKoin {
      androidContext(this@TabsApplication)
      modules(androidAppModule)
    }.koin
    koin.get<BackupStaging>().deleteLeftovers()
    deviceBackupRecords().delete()
    koin.get<ReminderNotifier>().ensureChannel()
    koin.get<ApplicationScope>().launch {
      koin.get<ReminderScheduler>().reschedule()
    }
  }
}
