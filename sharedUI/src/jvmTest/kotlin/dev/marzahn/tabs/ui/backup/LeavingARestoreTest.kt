package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.RestoreResult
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
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LeavingARestoreTest {
  private val dispatcher = StandardTestDispatcher()
  private val harness = RestoreHarness()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun onceClosedNothingIsRestored() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    val viewModel = harness.openPickedFile(files)
    val backup = assertIs<RestoreStep.Confirming>(viewModel.step).backup

    viewModel.close()
    viewModel.restore()
    runCurrent()
    harness.screen.clear()

    assertEquals(RestoreExit.Back, viewModel.exit)
    assertTrue(files.restored.isEmpty())
    assertEquals(listOf(backup), files.closed)
  }

  @Test
  fun closingWhileRestoringChangesNothing() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    val viewModel = harness.openPickedFile(files)
    viewModel.restore()
    runCurrent()

    viewModel.close()
    assertEquals<RestoreProgress>(RestoreProgress.Underway(RestoreStep.Restoring), viewModel.progress.value)
    assertTrue(files.closed.isEmpty())

    files.endRestore(RestoreResult.Restored)
    runCurrent()
    viewModel.close()
    assertEquals(RestoreExit.Today, viewModel.exit)
  }

  @Test
  fun aFailureCountsAsSaidOnlyOnceItsPageIsClosed() = runTest(dispatcher) {
    val pageThatGoes = failedRestore()
    harness.screen.clear()
    assertIs<RestoreStep.NothingRestored>(pageThatGoes.step)
    assertEquals(0, harness.notices.failuresSaid)

    failedRestore().close()
    assertEquals(1, harness.notices.failuresSaid)
  }

  context(scope: TestScope)
  private fun failedRestore(): RestoreBackupViewModel {
    val files = FakeRestoreFiles()
    val viewModel = harness.openPickedFile(files)
    viewModel.restore()
    scope.runCurrent()
    files.endRestore(RestoreResult.NothingRestored)
    scope.runCurrent()
    return viewModel
  }

  @Test
  fun closingWhileTheFileIsStillOpeningStopsIt() = runTest(dispatcher) {
    val viewModel = harness.openPickedFile(FakeRestoreFiles(password = "correct horse"))
    viewModel.changePassword("correct horse")
    viewModel.openWithPassword()

    viewModel.close()
    runCurrent()

    assertEquals(RestoreExit.Back, viewModel.exit)
  }

  @Test
  fun afterAStopTabsLeavesForTheScreenBehindOrForTodayOnceARestoreHadBegun() = runTest(dispatcher) {
    val files = FakeRestoreFiles()
    val viewModel = harness.openPickedFile(files)
    assertEquals(RestoreExit.Back, harness.reopenAfterStop(files).exit)

    viewModel.restore()

    assertEquals(RestoreExit.Today, harness.reopenAfterStop(files).exit)
  }
}
