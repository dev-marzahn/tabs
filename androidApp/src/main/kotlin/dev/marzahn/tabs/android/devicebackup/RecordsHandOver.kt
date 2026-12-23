package dev.marzahn.tabs.android.devicebackup

import android.content.Context
import dev.marzahn.tabs.android.reminders.ReminderCoordinator
import java.io.File

internal fun Context.deviceBackupRecords() = File(filesDir, "device-backup/records.tabsbackup")

internal class RecordsHandOver(
  private val records: File,
  private val writeRecords: suspend (File) -> Unit,
  private val reminders: ReminderCoordinator,
  private val onCatchUpFailed: (Throwable) -> Unit,
) {
  suspend fun run(mayLeaveThePhone: Boolean, send: () -> Unit) {
    records.delete()
    try {
      if (mayLeaveThePhone) {
        records.parentFile?.mkdirs()
        writeRecords(records)
        send()
      }
    } finally {
      records.delete()
      catchUpOnReminders()
    }
  }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun catchUpOnReminders() {
    try {
      reminders.onAlarmsHeldBack()
    } catch (failure: Throwable) {
      onCatchUpFailed(failure)
    }
  }
}
