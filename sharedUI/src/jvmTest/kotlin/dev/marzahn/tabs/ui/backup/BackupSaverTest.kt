package dev.marzahn.tabs.ui.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BackupSaverTest {
  private val dispatcher = StandardTestDispatcher()
  private val harness = BackupSaveHarness(dispatcher)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSaveCutShortDeletesWhatItWroteAndTellsWhatIsLost() = runTest(dispatcher) {
    val newFile = FakeDestination(size = 0)
    assertEquals(BackupSave.NotSaved(SaveRemains()), fail(SaveStep.Writing, newFile))
    assertFalse(newFile.exists)

    val olderFile = FakeDestination(size = 500)
    assertEquals(BackupSave.NotSaved(SaveRemains(replacedFileIsGone = true)), fail(SaveStep.Writing, olderFile))
    assertFalse(olderFile.exists)

    assertEquals(
      BackupSave.NotSaved(SaveRemains(fileLeft = FileLeft.Incomplete)),
      fail(SaveStep.Writing, FakeDestination(size = null, canDelete = false)),
    )
  }

  @Test
  fun aSaveThatFailsBeforeWritingDeletesOnlyAFileKnownToBeEmpty() = runTest(dispatcher) {
    val emptyFile = FakeDestination(size = 0)
    assertEquals(BackupSave.NotSaved(SaveRemains()), fail(SaveStep.Copying, emptyFile))
    assertFalse(emptyFile.exists)

    val olderFile = FakeDestination(size = 500)
    assertEquals(BackupSave.NotSaved(SaveRemains()), fail(SaveStep.Copying, olderFile))
    assertTrue(olderFile.exists)

    val fileOfUnknownSize = FakeDestination(size = null)
    assertEquals(
      BackupSave.NotSaved(SaveRemains(fileLeft = FileLeft.MaybeOlder)),
      fail(SaveStep.Copying, fileOfUnknownSize),
    )
    assertTrue(fileOfUnknownSize.exists)
  }

  @Test
  fun anOlderFileIsNeverOpenedWhenTheSaveCannotBeRecorded() = runTest(dispatcher) {
    harness.records.canWrite = { false }
    val olderFile = FakeDestination(size = 500)

    val saver = harness.save(FakeBackupFiles(), olderFile)

    assertEquals<BackupSave>(BackupSave.NotSaved(SaveRemains()), saver.save.value)
    assertTrue(olderFile.exists)
  }

  @Test
  fun aRunningSaveIsNotTakenForAnUnfinishedOne() = runTest(dispatcher) {
    val file = FakeDestination()
    val saver = harness.save(FakeBackupFiles(hangAt = SaveStep.Writing), file)

    saver.recoverAfterStop()
    runCurrent()

    assertIs<BackupSave.InProgress>(saver.save.value)
    assertTrue(file.exists)
  }

  @Test
  fun aPlaceChosenLateIsCleanedUpOnlyOnceARunningSaveHasEndedAndItsResultWasSaid() = runTest(dispatcher) {
    val file = FakeDestination(place = "running")
    val lateFile = FakeDestination(place = "late")
    val files = FakeBackupFiles().apply { gate = CompletableDeferred() }
    val saver = harness.save(files, file)

    saver.placeChosenAfterStop(lateFile)
    runCurrent()
    assertIs<BackupSave.InProgress>(saver.save.value)
    assertEquals<BackupSaveRecord?>(UnfinishedSave("running", sizeBefore = 0), harness.records.record)

    files.gate?.complete(Unit)
    runCurrent()
    assertEquals<BackupSave>(BackupSave.Saved(hasPassword = false), saver.save.value)

    saver.acknowledgeResult()
    runCurrent()
    assertEquals<BackupSave>(BackupSave.FromBeforeStop(BackupSave.CutOff(SaveRemains())), saver.save.value)
    assertFalse(lateFile.exists)
    assertTrue(file.exists)
  }

  context(_: TestScope)
  private fun fail(failAt: SaveStep, destination: FakeDestination): BackupSave =
    harness.save(FakeBackupFiles(failAt = failAt), destination).save.value
}
