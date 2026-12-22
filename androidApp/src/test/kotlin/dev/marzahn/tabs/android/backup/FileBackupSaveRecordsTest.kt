package dev.marzahn.tabs.android.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.ui.backup.BackupDestinations
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.backup.FileLeft
import dev.marzahn.tabs.ui.backup.SaveRemains
import dev.marzahn.tabs.ui.backup.UnfinishedSave
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileBackupSaveRecordsTest {
  private val directory = Files.createTempDirectory("records").toFile()

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  @Test
  fun theLatestRecordIsReadAfterARestartUntilItIsCleared() {
    val records = listOf(
      UnfinishedSave("content://place"),
      UnfinishedSave("content://place", sizeBefore = 500, hasBegunWriting = true),
      BackupSave.Saved(hasPassword = true),
      BackupSave.NotSaved(SaveRemains(replacedFileIsGone = true)),
      BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.MaybeOlder)),
    )

    for (record in records) {
      assertTrue(FileBackupSaveRecords(directory).write(record))
      assertEquals(record, FileBackupSaveRecords(directory).read())
    }
    FileBackupSaveRecords(directory).clear()

    assertNull(FileBackupSaveRecords(directory).read())
  }

  @Test
  fun aPlaceLeftByAStopWhileItWasWrittenIsGoneOnceTabsOpens() {
    directory.resolve("backup-save.json.next").writeText("""{"type":"unfinished","place":"content://place"}""")

    BackupSaver(NoBackupFiles, FileBackupSaveRecords(directory), NoDestinations).recoverAfterStop()

    assertEquals(emptyList(), directory.list().orEmpty().toList())
  }

  @Test
  fun aRecordThatCannotBeReadOrWrittenIsReportedWithoutACrash() {
    directory.resolve("backup-save.json").writeText("""{"type":"fromANewerTabs"}""")
    assertNull(FileBackupSaveRecords(directory).read())

    assertFalse(FileBackupSaveRecords(directory.resolve("missing")).write(UnfinishedSave("content://place")))
  }

  private object NoBackupFiles : BackupFiles {
    override suspend fun create(password: String?, to: BackupSink) = error("Nothing is saved here")

    override suspend fun open(from: BackupSource, password: String?) = error("Nothing is opened here")

    override suspend fun restore(backup: OpenedBackup) = error("Nothing is restored here")
  }

  private object NoDestinations : BackupDestinations {
    override fun at(place: String) = error("No file is touched here")

    override fun releaseAllAccess() = Unit
  }
}
