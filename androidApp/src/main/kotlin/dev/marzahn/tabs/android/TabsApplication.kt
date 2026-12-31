package dev.marzahn.tabs.android

import android.app.Application
import dev.marzahn.tabs.android.devicebackup.deviceBackupRecords
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.reminders.FirstUnlock
import dev.marzahn.tabs.android.reminders.ReminderCoordinator
import dev.marzahn.tabs.android.reminders.ReminderNotifier
import dev.marzahn.tabs.android.reminders.onFirstActivity
import dev.marzahn.tabs.android.reminders.onceUnlocked
import dev.marzahn.tabs.logic.backup.BackupStaging
import dev.marzahn.tabs.logic.stock.LowStockNotification
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TabsApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    val koin = startKoin {
      androidContext(this@TabsApplication)
      modules(androidAppModule)
    }.koin
    val scope = koin.get<ApplicationScope>()
    onceUnlocked(koin.get<FirstUnlock>()) {
      koin.get<BackupStaging>().deleteLeftovers()
      deviceBackupRecords().delete()
      koin.get<ReminderNotifier>().ensureChannel()
      scope.launch { koin.get<ReminderCoordinator>().rescheduleUnlessAlarmPassed() }
      scope.launch { koin.get<LowStockNotification>().keepUpToDate() }
      onFirstActivity {
        scope.launch { koin.get<ReminderCoordinator>().reschedule() }
        scope.launch { koin.get<LowStockNotification>().updateAndShowIfMissing() }
      }
    }
  }
}
