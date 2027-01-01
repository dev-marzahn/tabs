package dev.marzahn.tabs.logic.backup

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class KnownRestoreFailureTest {
  private val directory: File = Files.createTempDirectory("tabs-known-restore-failure-test").toFile()
  private val driver = CommitWatchingDriver()

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun aFailedRestoreIsKnownAcrossStopsUntilItWasSaid() = withWatchedCommits(directory, driver) {
    val file = save()
    failToRestore(file)
    assertNotNull(failures.unsaid.value)

    val afterAStart = failuresAfterAStart()
    val failure = assertNotNull(afterAStart.unsaid.value)
    assertNotNull(failuresAfterAStart().unsaid.value)
    afterAStart.markAsSaid(failure)

    assertNull(afterAStart.unsaid.value)
    assertNull(failuresAfterAStart().unsaid.value)
  }

  @Test
  fun aNewRestoreEndsTheEarlierFailureAndIsNotCalledFailedWhenCutOffOrDone() = withWatchedCommits(directory, driver) {
    val file = save()
    failToRestore(file)
    val cutOff = File(directory, "cut-off")
    driver.beforeCommit = {
      assertNull(failures.unsaid.value)
      temporaryDirectory.copyRecursively(cutOff)
    }

    assertEquals(RestoreResult.Restored, backups.restore(open(file).opened()))

    assertNull(FileRestoreFailures(cutOff).unsaid.value)
    assertNull(failures.unsaid.value)
    assertNull(failuresAfterAStart().unsaid.value)
  }

  @Test
  fun sayingAnEarlierFailureLeavesTheLatestUnsaid() = withWatchedCommits(directory, driver) {
    val file = save()
    failToRestore(file)
    val earlier = assertNotNull(failures.unsaid.value)
    failToRestore(file)

    failures.markAsSaid(earlier)

    assertNotNull(failures.unsaid.value)
    assertNotNull(failuresAfterAStart().unsaid.value)
  }

  @Test
  fun aRestoreWhoseBeginningCannotBeSavedChangesNothingAndIsKnownAsFailed() = withBackupHarness {
    val opened = open(save()).opened()
    val saved = database.everyTable()
    recordOnlyInThisInstall()
    val old = database.everyTable()
    assertNotEquals(saved, old)
    val unsavable = FileRestoreFailures(File(directory, "missing"))

    assertEquals(RestoreResult.NothingRestored, backupsWith(staging, unsavable).restore(opened))

    assertEquals(old, database.everyTable())
    assertNotNull(unsavable.unsaid.value)
  }

  private suspend fun BackupHarness.failToRestore(file: ByteArray) {
    val opened = open(file).opened()
    driver.beforeCommit = ::failAsWithFullStorage
    assertEquals(RestoreResult.NothingRestored, backups.restore(opened))
    driver.beforeCommit = {}
  }
}
