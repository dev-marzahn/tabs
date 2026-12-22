package dev.marzahn.tabs.ui.backup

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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SaveAfterStopTest {
  private val dispatcher = StandardTestDispatcher()
  private val harness = BackupSaveHarness(dispatcher)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aStopBeforeWritingBeganLeavesAnOlderFileAndDeletesAnEmptyOne() = runTest(dispatcher) {
    val emptyFile = FakeDestination(size = 0)
    assertEquals(BackupSave.CutOff(SaveRemains()), stopAndReopen(SaveStep.Copying, emptyFile))
    assertFalse(emptyFile.exists)

    val olderFile = FakeDestination(size = 500)
    assertEquals(BackupSave.CutOff(SaveRemains()), stopAndReopen(SaveStep.Copying, olderFile))
    assertTrue(olderFile.exists)

    val fileOfUnknownSize = FakeDestination(size = null)
    assertEquals(
      BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.MaybeOlder)),
      stopAndReopen(SaveStep.Copying, fileOfUnknownSize),
    )
    assertTrue(fileOfUnknownSize.exists)
  }

  @Test
  fun aStopAfterWritingBeganDeletesTheFileAndTellsWhatIsLost() = runTest(dispatcher) {
    val newFile = FakeDestination(size = 0)
    assertEquals(BackupSave.CutOff(SaveRemains()), stopAndReopen(SaveStep.Writing, newFile) { size = 200 })
    assertFalse(newFile.exists)
    assertFalse(newFile.isAccessKept)

    val olderFile = FakeDestination(size = 500)
    assertEquals(
      BackupSave.CutOff(SaveRemains(replacedFileIsGone = true)),
      stopAndReopen(SaveStep.Writing, olderFile) { size = 200 },
    )
    assertFalse(olderFile.exists)

    assertEquals(
      BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.Incomplete)),
      stopAndReopen(SaveStep.Writing, FakeDestination(size = 0, canDelete = false)) { size = null },
    )
  }

  @Test
  fun aStopRightAfterAnOlderFileWasEmptiedTellsThatItIsGone() = runTest(dispatcher) {
    val olderFile = FakeDestination(size = 500)

    val told = stopAndReopen(SaveStep.Copying, olderFile) { size = 0 }

    assertEquals(BackupSave.CutOff(SaveRemains(replacedFileIsGone = true)), told)
    assertFalse(olderFile.exists)
  }

  @Test
  fun aResultNotYetSaidIsSaidAfterEveryStopUntilItIsAcknowledged() = runTest(dispatcher) {
    val file = FakeDestination()
    val results = listOf(
      BackupSave.Saved(hasPassword = false) to { harness.save(FakeBackupFiles(), file) },
      BackupSave.NotSaved(SaveRemains()) to { harness.save(FakeBackupFiles(failAt = SaveStep.Writing), file) },
      BackupSave.CutOff(SaveRemains()) to {
        harness.save(FakeBackupFiles(hangAt = SaveStep.Writing), file)
        harness.reopen(file)
      },
    )

    for ((result, endSave) in results) {
      endSave()

      val reopened = harness.reopen(file)
      assertEquals<BackupSave>(BackupSave.FromBeforeStop(result), reopened.save.value)
      reopened.acknowledgeResult()

      assertEquals(BackupSave.None, harness.reopen(file).save.value)
    }
  }

  @Test
  fun aPlaceChosenInAPickerThatOutlivedTabsIsCleanedUpAndTold() = runTest(dispatcher) {
    val file = FakeDestination(size = 0)
    val saver = harness.saver()

    saver.placeChosenAfterStop(file)
    runCurrent()

    assertEquals<BackupSave>(BackupSave.FromBeforeStop(BackupSave.CutOff(SaveRemains())), saver.save.value)
    assertFalse(file.exists)
  }

  @Test
  fun aSavedBackupWhoseResultCannotBeRecordedIsNotDeletedAfterAStop() = runTest(dispatcher) {
    harness.records.canWrite = { it is UnfinishedSave }
    val file = FakeDestination()
    harness.save(FakeBackupFiles(), file)

    val reopened = harness.reopen(file)

    assertEquals(BackupSave.None, reopened.save.value)
    assertNull(harness.records.record)
    assertTrue(file.exists)
  }

  @Test
  fun accessStillKeptByASaveThatEndedIsReleasedAfterAStop() = runTest(dispatcher) {
    for (record in listOf(BackupSave.Saved(hasPassword = false), null)) {
      harness.records.record = record
      val file = FakeDestination().apply { keepAccess() }

      harness.reopen(file)

      assertFalse(file.isAccessKept)
      assertTrue(file.exists)
    }
  }

  @Test
  fun aFormBroughtBackTellsTheSaveBeforeTheStopApartFromItsOwn() = runTest(dispatcher) {
    val saved = BackupSave.Saved(hasPassword = false)
    val cutOff = BackupSave.CutOff(SaveRemains())

    for ((record, told) in listOf(saved to saved, UnfinishedSave("place") to cutOff)) {
      harness.records.record = record
      val form = harness.form(harness.saver().apply { recoverAfterStop() })
      runCurrent()

      assertEquals(BackupSave.FromBeforeStop(told), form.saveBeforeStop.value)
      assertEquals(BackupSave.None, form.save.value)
    }
  }

  @Test
  fun thePickerStaysClosedWhileAnUnfinishedFileIsDeleted() = runTest(dispatcher) {
    harness.records.record = UnfinishedSave("place")
    val form = harness.form(harness.saver().apply { recoverAfterStop() })
    form.selectChoice(PasswordChoice.NoPassword)

    form.chooseWhereToSave()
    runCurrent()

    assertTrue(harness.picker.suggestedNames.isEmpty())
  }

  context(_: TestScope)
  private fun stopAndReopen(
    stopAt: SaveStep,
    destination: FakeDestination,
    whileStopped: FakeDestination.() -> Unit = {},
  ): BackupSave.Result {
    harness.save(FakeBackupFiles(hangAt = stopAt), destination)
    destination.whileStopped()
    return assertIs<BackupSave.FromBeforeStop>(harness.reopen(destination).save.value).result
  }
}
