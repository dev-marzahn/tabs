package dev.marzahn.tabs.android

import android.app.Application
import dev.marzahn.tabs.android.devicebackup.deviceBackupRecords
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.reminders.ReminderCoordinator
import dev.marzahn.tabs.android.reminders.ReminderNotifier
import dev.marzahn.tabs.android.reminders.onFirstActivity
import dev.marzahn.tabs.logic.backup.BackupStaging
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
    val scope = koin.get<ApplicationScope>()
    scope.launch { koin.get<ReminderCoordinator>().rescheduleUnlessAlarmPassed() }
    onFirstActivity {
      scope.launch { koin.get<ReminderCoordinator>().catchUpAfterGap() }
    }
  }
}
