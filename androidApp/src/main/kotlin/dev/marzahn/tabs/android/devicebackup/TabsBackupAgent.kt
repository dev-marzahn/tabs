package dev.marzahn.tabs.android.devicebackup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.annotation.RequiresApi
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.lock.APP_LOCK_PREFERENCES
import dev.marzahn.tabs.android.reminders.ReminderCoordinator
import dev.marzahn.tabs.logic.backup.DeviceBackup
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.logic.stock.LowStockNotification
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

private const val TAG = "TabsBackupAgent"

class TabsBackupAgent : BackupAgent() {
  @Suppress("TooGenericExceptionCaught")
  override fun onFullBackup(data: FullBackupDataOutput) {
    try {
      val koin = koinAlsoWithoutTabsApplication()
      val handOver = RecordsHandOver(
        records = deviceBackupRecords(),
        writeRecords = koin.get<DeviceBackup>()::writeTo,
        catchUpOnAlarmsHeldBack = {
          koin.get<LowStockNotification>().updateAlsoIfRemindersFail {
            koin.get<ReminderCoordinator>().onAlarmsHeldBack()
          }
        },
        onCatchUpFailed = { logFailure("Notifications due during the device backup may be missing", it) },
      )
      whileAndroidWaits { handOver.run(data.mayLeaveThePhone()) { super.onFullBackup(data) } }
    } catch (failure: Throwable) {
      logFailure("Giving up the device backup", failure)
      dieBeforeAndroidTakesTheBackupAsComplete()
    }
  }

  private fun logFailure(consequence: String, failure: Throwable) {
    Log.w(TAG, "$consequence: ${failure::class.simpleName}")
  }

  override fun onRestoreFinished() {
    val records = deviceBackupRecords()
    val result = try {
      whileAndroidWaits { koinAlsoWithoutTabsApplication().get<DeviceBackup>().restoreFrom(records) }
    } finally {
      records.delete()
    }
    if (result == RestoreResult.NothingRestored) deleteSharedPreferences(APP_LOCK_PREFERENCES)
  }

  override fun onBackup(
    oldState: ParcelFileDescriptor?,
    data: BackupDataOutput?,
    newState: ParcelFileDescriptor?,
  ) = Unit

  override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

  private fun dieBeforeAndroidTakesTheBackupAsComplete() = Process.killProcess(Process.myPid())

  @Suppress("RunBlockingOutsideMain")
  private fun <Result> whileAndroidWaits(work: suspend () -> Result): Result = runBlocking { work() }

  private fun koinAlsoWithoutTabsApplication(): Koin =
    GlobalContext.getOrNull() ?: startKoin {
      androidContext(applicationContext)
      modules(androidAppModule)
    }.koin
}

private fun FullBackupDataOutput.mayLeaveThePhone(): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && mayLeaveThePhone(transportFlags)

@RequiresApi(Build.VERSION_CODES.P)
internal fun mayLeaveThePhone(transportFlags: Int): Boolean {
  val safeWays = BackupAgent.FLAG_CLIENT_SIDE_ENCRYPTION_ENABLED or BackupAgent.FLAG_DEVICE_TO_DEVICE_TRANSFER
  return transportFlags and safeWays != 0
}
