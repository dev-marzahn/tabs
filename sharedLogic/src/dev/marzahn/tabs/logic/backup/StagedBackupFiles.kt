package dev.marzahn.tabs.logic.backup

import androidx.sqlite.SQLiteException
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.lastRestoreId
import dev.marzahn.tabs.logic.database.replaceEveryRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.time.Clock

@Suppress("LongParameterList")
internal class StagedBackupFiles(
  private val liveDatabase: TabsDatabase,
  private val clock: Clock,
  private val staging: BackupStaging,
  private val reminders: ReminderReset,
  private val screenWrites: ScreenWrites,
  private val failures: FileRestoreFailures,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupFiles {
  override suspend fun create(password: String?, to: BackupSink) {
    val copy = staging.newCopy()
    try {
      withContext(dispatcher) {
        copy.createDirectory()
        val savedAt = clock.now()
        liveDatabase.copyInto(copy.database.path)
        to.open().use { writeBackup(it, copy.database, savedAt, password) }
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      throw BackupNotSavedException()
    } finally {
      copy.deleteEvenIfCancelled()
    }
  }

  override suspend fun open(from: BackupSource, password: String?): BackupOpenResult {
    val copy = staging.newCopy()
    var opened: OpenedBackup? = null
    return try {
      opened = withContext(dispatcher) { copy.fill(from, password) }
      BackupOpenResult.Opened(opened)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (refused: BackupRefusedException) {
      BackupOpenResult.Refused(refused.reason)
    } catch (_: Exception) {
      BackupOpenResult.Refused(BackupRefusal.CouldNotBeOpened)
    } finally {
      if (opened == null) copy.deleteEvenIfCancelled()
    }
  }

  override suspend fun restore(backup: OpenedBackup): RestoreResult = withContext(NonCancellable + dispatcher) {
    failures.keepFailureOf { restore(backup, PassedDoses.RemindedOfOnce, beforeReplacing = {}) }
  }

  suspend fun restore(
    backup: OpenedBackup,
    passedDoses: PassedDoses,
    beforeReplacing: suspend (restoreId: Int) -> Unit,
  ): RestoreResult = withContext(NonCancellable + dispatcher) {
    try {
      val remindersSet = reminders.resetAfter(passedDoses) { restoreId ->
        beforeReplacing(restoreId)
        replaceLiveRows(backup, restoreId)
      }
      backup.close()
      if (remindersSet) RestoreResult.Restored else RestoreResult.RestoredWithoutReminders
    } catch (_: Exception) {
      RestoreResult.NothingRestored
    }
  }

  private suspend fun replaceLiveRows(backup: OpenedBackup, restoreId: Int) {
    try {
      liveDatabase.replaceEveryRow(backup.databasePath, restoreId) { screenWrites.onDataReplaced(restoreId) }
    } catch (failure: SQLiteException) {
      val committed = liveDatabase.lastRestoreId() == restoreId
      if (committed) screenWrites.onDataReplaced(restoreId) else throw failure
    }
  }

  private suspend fun StagedCopy.fill(from: BackupSource, password: String?): OpenedBackup {
    createDirectory()
    from.open().use { copyPickedFile(it, pickedFile) }
    val contents = readBackup(pickedFile, password, database)
    pickedFile.delete()
    val medicationCount = migrateAndCountMedications(database.path, contents.databaseVersion, staging::openDatabase)
    return OpenedBackup(contents.savedAt, medicationCount, database.path, ::delete)
  }

  private suspend fun StagedCopy.deleteEvenIfCancelled() = withContext(NonCancellable + dispatcher) { delete() }
}
