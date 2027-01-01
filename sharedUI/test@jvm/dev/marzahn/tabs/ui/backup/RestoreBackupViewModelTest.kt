package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupRefusal
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val PASSWORD = "correct horse"

@OptIn(ExperimentalCoroutinesApi::class)
class RestoreBackupViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val harness = RestoreHarness()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun afterAWrongPasswordTheSameFileOpensWithTheRightOne() = runTest(dispatcher) {
    val files = FakeRestoreFiles(PASSWORD)
    val viewModel = harness.openPickedFile(files)
    assertIs<RestoreStep.EnteringPassword>(viewModel.step)

    viewModel.openWithPassword()
    assertEquals(RestorePasswordError.Missing, viewModel.enteringPassword().error)

    viewModel.changePassword("correct house")
    viewModel.openWithPassword()
    assertTrue(viewModel.enteringPassword().isChecking)
    runCurrent()
    assertEquals(RestorePasswordError.Wrong, viewModel.enteringPassword().error)
    assertEquals("correct house", viewModel.enteringPassword().password)

    viewModel.changePassword(PASSWORD)
    viewModel.openWithPassword()
    runCurrent()

    assertIs<RestoreStep.Confirming>(viewModel.step)
    assertEquals<List<BackupSource>>(List(3) { harness.file }, files.openedFiles)
  }

  @Test
  fun thePasswordIsInNoSavedStateAndNoText() = runTest(dispatcher) {
    val viewModel = harness.openPickedFile(FakeRestoreFiles(PASSWORD))
    viewModel.changePassword(PASSWORD)

    assertFalse(PASSWORD in viewModel.step.toString())
    assertTrue(harness.savedState.keys().none { PASSWORD in harness.savedState.get<Any>(it).toString() })
  }

  @Test
  fun theConfirmationSaysWhatIsReplacedAndNothingIsRestoredBeforeIt() = runTest(dispatcher) {
    harness.medications.add(
      Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    val files = FakeRestoreFiles()

    val confirming = assertIs<RestoreStep.Confirming>(harness.openPickedFile(files).step)

    assertEquals(LocalDateTime(2026, 12, 14, 13, 0), confirming.savedAt)
    assertEquals(1, confirming.medicationsInTabs)
    assertTrue(files.restored.isEmpty())

    harness.screen.clear()
    assertEquals(listOf(confirming.backup), files.closed)
  }

  @Test
  fun aFileThatCannotBeOpenedIsNotCalledDamagedAndOpensOnceItCan() = runTest(dispatcher) {
    val files = FakeRestoreFiles().apply { refusal = BackupRefusal.CouldNotBeOpened }
    val viewModel = harness.openPickedFile(files)
    assertEquals(RestoreStep.FileRefused(harness.file, FileProblem.CouldNotBeOpened), viewModel.step)

    files.refusal = null
    viewModel.openAgain()
    runCurrent()

    assertIs<RestoreStep.Confirming>(viewModel.step)
  }

  @Test
  fun aRefusedFileStaysOnScreenUntilAnotherOneIsPicked() = runTest(dispatcher) {
    val files = FakeRestoreFiles().apply { refusal = BackupRefusal.Damaged }
    val viewModel = harness.openPickedFile(files)
    val refused = RestoreStep.FileRefused(harness.file, FileProblem.Damaged)

    viewModel.chooseAnotherFile()
    runCurrent()
    harness.picker.answerOpening(FileChoice.Closed)
    runCurrent()
    assertEquals(refused, viewModel.step)

    files.refusal = null
    val otherFile = backupSource("other")
    viewModel.chooseAnotherFile()
    runCurrent()
    harness.picker.answerOpening(FileChoice.Chosen(otherFile))
    runCurrent()

    assertIs<RestoreStep.Confirming>(viewModel.step)
    assertEquals<List<BackupSource>>(listOf(harness.file, otherFile), files.openedFiles)
  }

  @Test
  fun aFailedRestoreCanBeTriedAgainWithTheSameBackup() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    val viewModel = harness.openPickedFile(files)
    val backup = assertIs<RestoreStep.Confirming>(viewModel.step).backup

    viewModel.restore()
    runCurrent()
    files.endRestore(RestoreResult.NothingRestored)
    runCurrent()
    assertEquals(RestoreStep.NothingRestored(backup), viewModel.step)
    assertEquals(RestoreExit.Back, harness.reopenAfterStop(files).exit)
    assertTrue(harness.notices.posted.isEmpty())

    viewModel.restore()
    runCurrent()
    files.endRestore(RestoreResult.Restored)
    runCurrent()
    assertEquals(listOf(PostedNotice(medicationCount = 3, remindersAreSet = true)), harness.notices.posted)

    assertEquals(RestoreExit.Today, viewModel.exit)
    assertEquals(listOf(backup, backup), files.restored)
    assertTrue(files.closed.isEmpty())
  }

  @Test
  fun aFileIsNotBlamedWhenTabsCannotReadItsOwnMedications() = runTest(dispatcher) {
    harness.medicationDao.failObserve = true

    assertEquals(RestoreStep.MedicationsUnreadable, harness.openPickedFile(FakeRestoreFiles()).step)
  }

  @Test
  fun aRestoreWhoseRemindersCouldNotBeSetIsPostedAsThatEvenWithItsScreenGone() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    harness.openPickedFile(files).restore()
    runCurrent()
    harness.screen.clear()

    files.endRestore(RestoreResult.RestoredWithoutReminders)
    runCurrent()

    assertEquals(listOf(PostedNotice(medicationCount = 3, remindersAreSet = false)), harness.notices.posted)
  }

  @Test
  fun aBackupBeingRestoredIsDeletedOnlyOnceTheRestoreHasFailedWhenItsScreenIsGone() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    harness.openPickedFile(files).restore()
    runCurrent()

    harness.screen.clear()
    runCurrent()
    assertTrue(files.closed.isEmpty())

    files.endRestore(RestoreResult.NothingRestored)
    runCurrent()
    assertEquals(files.restored, files.closed)
  }
}

private fun RestoreBackupViewModel.enteringPassword() = assertIs<RestoreStep.EnteringPassword>(step)
