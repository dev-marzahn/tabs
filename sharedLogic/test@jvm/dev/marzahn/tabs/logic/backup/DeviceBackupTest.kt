package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeviceBackupTest {
  private val directory: File = Files.createTempDirectory("tabs-device-backup-test").toFile()
  private val file = File(directory, "records.tabsbackup")

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun aFreshInstallGetsEveryRecordBackAndIsToldTheBackupsTimeUntilTheNoticeIsClosed() = withBackupHarness {
    deviceBackup().writeTo(file)
    val saved = database.everyTable()
    saved.forEach { (table, rows) -> assertTrue(rows.isNotEmpty(), "No $table in the backup") }

    onAFreshInstall {
      val restores = InMemoryDeviceRestoreRecord()
      deviceBackup(restores).restoreFrom(file)

      assertEquals(saved, database.everyTable())
      assertEquals(PassedDoses.NeverRemindedOf, reminders.latestPassedDoses)
      assertEquals(savedAt, noticeAfterAStart(restores).backedUpAt.first())

      noticeAfterAStart(restores).close()
      assertNull(noticeAfterAStart(restores).backedUpAt.first())
    }
  }

  @Test
  fun restoringABackupFileEndsTheNotice() = withBackupHarness {
    deviceBackup().writeTo(file)
    val backupFile = save()
    val restores = InMemoryDeviceRestoreRecord()
    deviceBackup(restores).restoreFrom(file)
    assertEquals(savedAt, noticeAfterAStart(restores).backedUpAt.first())

    backups.restore(open(backupFile).opened())

    assertEquals(PassedDoses.RemindedOfOnce, reminders.latestPassedDoses)
    assertNull(noticeAfterAStart(restores).backedUpAt.first())
  }

  @Test
  fun aCutShortDeviceBackupRestoresNothingAndGivesNoNotice() = withBackupHarness {
    deviceBackup().writeTo(file)
    file.writeBytes(file.readBytes().dropLast(1).toByteArray())

    onAFreshInstall {
      val restores = InMemoryDeviceRestoreRecord()
      deviceBackup(restores).restoreFrom(file)

      assertNothingWasRestored(restores)
    }
  }

  @Test
  fun aRestoreStoppedBeforeItsCommitGivesNoNotice() = withBackupHarness {
    val restores = InMemoryDeviceRestoreRecord()
    restores.save(DeviceRestore(restoreId = 99, backedUpAt = savedAt))

    assertNull(noticeAfterAStart(restores).backedUpAt.first())
  }

  @Test
  fun aDeviceBackupWithoutAMedicationGivesNoNotice() = runBlocking {
    onAFreshInstall { deviceBackup().writeTo(file) }

    onAFreshInstall {
      val restores = InMemoryDeviceRestoreRecord()
      deviceBackup(restores).restoreFrom(file)

      assertNothingWasRestored(restores)
    }
  }

  private suspend fun BackupHarness.assertNothingWasRestored(restores: DeviceRestoreRecord) {
    assertTrue(database.everyTable().values.all { it.isEmpty() })
    assertNull(noticeAfterAStart(restores).backedUpAt.first())
  }

  private fun BackupHarness.deviceBackup(restores: DeviceRestoreRecord = InMemoryDeviceRestoreRecord()) =
    DeviceBackup(backupsWith(staging), restores)

  private fun BackupHarness.noticeAfterAStart(restores: DeviceRestoreRecord): DeviceRestoreNotice =
    RecordedDeviceRestoreNotice(restores, database)

  private suspend fun onAFreshInstall(block: suspend BackupHarness.() -> Unit) {
    val database: TabsDatabase = createInMemoryTabsDatabase()
    val harness = BackupHarness(database)
    try {
      harness.block()
    } finally {
      database.close()
      harness.temporaryDirectory.deleteRecursively()
    }
  }
}

private class InMemoryDeviceRestoreRecord : DeviceRestoreRecord {
  override val latest = MutableStateFlow<DeviceRestore?>(null)

  override suspend fun save(restore: DeviceRestore) {
    latest.value = restore
  }

  override suspend fun clear() {
    latest.value = null
  }
}
