package dev.marzahn.tabs.logic.backup

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.experimental.xor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FORMAT_VERSION_AT = 8
private const val DATABASE_VERSION_AT = 12
private const val ITERATIONS_AT = 16
private const val DATABASE_AT = 28
private const val CHECKSUM_BYTES = 32

class BackupRefusalTest {
  @Test
  fun aFileThatIsNoTabsBackupIsToldApartFromADamagedOne() = withBackupHarness {
    assertRefused(BackupRefusal.NotATabsBackup, open(byteArrayOf()))
    for (password in listOf(null, PASSWORD)) {
      val file = save(password)

      assertRefused(BackupRefusal.NotATabsBackup, open(file.withFlippedByte(at = 0)))
      assertRefused(BackupRefusal.Damaged, open(file.withFlippedByte(at = DATABASE_VERSION_AT)))
      assertRefused(BackupRefusal.Damaged, open(file.withFlippedByte(at = file.size / 2)))
      assertRefused(BackupRefusal.Damaged, open(file.copyOf(file.size - 1_000)))
      assertRefused(BackupRefusal.Damaged, open(file.copyOf(10)))
    }
  }

  @Test
  fun aFileFromANewerTabsIsRefusedBeforeItsPasswordIsAskedFor() = withBackupHarness {
    for (password in listOf(null, PASSWORD)) {
      val file = save(password)

      for (versionAt in listOf(FORMAT_VERSION_AT, DATABASE_VERSION_AT)) {
        assertRefused(BackupRefusal.FromNewerTabs, open(file.withInt(at = versionAt, value = 99)))
      }
      assertRefused(BackupRefusal.FromNewerTabs, open(file.withInt(at = ITERATIONS_AT, value = 10_000_001)))
    }
  }

  @Test
  fun aMissingPasswordIsToldApartFromAWrongOne() = withBackupHarness {
    val file = save(PASSWORD)

    assertRefused(BackupRefusal.NeedsPassword, open(file))
    assertRefused(BackupRefusal.WrongPassword, open(file, "Correct horse"))
    open(file, PASSWORD).opened().close()
  }

  @Test
  fun aSourceThatCannotBeReadIsNeverCalledDamaged() = withBackupHarness {
    val file = save()
    val failingRead = object : InputStream() {
      override fun read(): Int = throw IOException()
    }
    val unreadable = listOf(
      BackupSource { throw SecurityException() },
      BackupSource { failingRead },
      BackupSource { SequenceInputStream(ByteArrayInputStream(file, 0, file.size / 2), failingRead) },
    )

    for (source in unreadable) {
      assertRefused(BackupRefusal.CouldNotBeOpened, backups.open(source, password = null))
    }
  }

  @Test
  fun storageThatFillsUpIsNeverCalledDamage() = withBackupHarness {
    val fullStorage = object : RoomDatabase.Callback() {
      override fun onOpen(connection: SQLiteConnection) {
        connection.execSQL("PRAGMA max_page_count = 1")
        connection.execSQL("CREATE TABLE filler AS SELECT zeroblob(1000000)")
      }
    }
    val file = save()

    val result = backupsWith(stagingWith { databaseBuilderAt(it).addCallback(fullStorage) })
      .open({ ByteArrayInputStream(file) }, password = null)

    assertRefused(BackupRefusal.CouldNotBeOpened, result)
  }

  @Test
  fun aCopyThatCannotBeLockedIsNeverCalledDamaged() = withBackupHarness {
    val file = save()
    val stagingWithoutLocks = stagingWith { path ->
      assertTrue(File("$path.lck").mkdir())
      databaseBuilderAt(path)
    }

    val result = backupsWith(stagingWithoutLocks).open({ ByteArrayInputStream(file) }, password = null)

    assertRefused(BackupRefusal.CouldNotBeOpened, result)
  }

  @Test
  fun aCopyTabsCannotReadInFullIsDamaged() = withBackupHarness {
    val file = save()
    val unreadableCopies = listOf(
      "CREATE TRIGGER t AFTER INSERT ON intakes BEGIN DELETE FROM medications; END",
      "CREATE VIEW v AS SELECT * FROM medications",
      "PRAGMA user_version = 2",
      "UPDATE medications SET form = 'Unknown' WHERE id = (SELECT min(id) FROM medications)",
      "UPDATE schedules SET start_date = 'Examplin' WHERE id = (SELECT min(id) FROM schedules)",
      "UPDATE schedule_times SET amount = 'none' WHERE schedule_id = (SELECT min(id) FROM schedules)",
      "UPDATE intakes SET kind = 'Unknown' WHERE id = (SELECT min(id) FROM intakes)",
      "UPDATE intakes SET medication_id = 99",
      "UPDATE intakes SET stock_id = (SELECT min(id) FROM stocks) WHERE kind = 'Skipped'",
      "UPDATE stocks SET count = 'none' WHERE id = (SELECT max(id) FROM stocks)",
      "UPDATE stocks SET count = '-1' WHERE id = (SELECT max(id) FROM stocks)",
      "UPDATE stocks SET count = '0.1234567890123456' WHERE id = (SELECT max(id) FROM stocks)",
      "UPDATE stocks SET warning_period_days = 91 WHERE id = (SELECT max(id) FROM stocks)",
      "UPDATE stocks SET warning_count = 'none' WHERE id = (SELECT max(id) FROM stocks)",
      "UPDATE refills SET quantity = '0'",
      "DROP TABLE intakes",
      "UPDATE room_master_table SET identity_hash = 'unknown'",
    )
    assertTrue(database.scheduleDao().getAll().size > 1)

    for (change in unreadableCopies) {
      assertRefused(BackupRefusal.Damaged, open(withChangedCopy(file, change)))
    }
  }
}

private fun BackupHarness.assertRefused(reason: BackupRefusal, result: BackupOpenResult) {
  assertEquals(BackupOpenResult.Refused(reason), result)
  assertEquals(emptyList(), stagedFiles)
}

private fun BackupHarness.withChangedCopy(file: ByteArray, statement: String): ByteArray {
  val copy = File(temporaryDirectory, "changed.db")
  copy.writeBytes(file.copyOfRange(DATABASE_AT, file.size - CHECKSUM_BYTES))
  BundledSQLiteDriver().open(copy.path).use { it.execSQL(statement) }
  return (file.copyOf(DATABASE_AT) + copy.readBytes()).withChecksum()
}

private fun ByteArray.withFlippedByte(at: Int) = copyOf().also { it[at] = it[at] xor 1 }

private fun ByteArray.withInt(at: Int, value: Int): ByteArray =
  copyOf(size - CHECKSUM_BYTES).also { ByteBuffer.wrap(it).putInt(at, value) }.withChecksum()

private fun ByteArray.withChecksum() = this + MessageDigest.getInstance("SHA-256").digest(this)
