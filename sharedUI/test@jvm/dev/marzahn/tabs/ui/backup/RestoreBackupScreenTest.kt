package dev.marzahn.tabs.ui.backup

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.backup.BackupRefusal
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class RestoreBackupScreenTest {
  private val dispatcher = StandardTestDispatcher()
  private val scope = TestScope(dispatcher)
  private val harness = RestoreHarness()
  private val backSwipe = BackSwipe()
  private var timesPopped = 0

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aBackSwipeMovesAnOpenedBackupAway() = assertBackPops<RestoreStep.Confirming>(FakeRestoreFiles())

  @Test
  fun aBackSwipeMovesThePasswordAway() =
    assertBackPops<RestoreStep.EnteringPassword>(FakeRestoreFiles(password = "correct horse"))

  @Test
  fun aBackSwipeMovesARefusedFileAway() =
    assertBackPops<RestoreStep.FileRefused>(FakeRestoreFiles().apply { refusal = BackupRefusal.Damaged })

  @Test
  fun backDoesNothingWhileRestoring() = runComposeUiTest {
    val viewModel = show(FakeRestoreFiles())
    viewModel.restore()
    scope.runCurrent()

    swipeBack()

    assertEquals(0, timesPopped)
    assertEquals<RestoreProgress>(RestoreProgress.Underway(RestoreStep.Restoring), viewModel.progress.value)
  }

  @Test
  fun backFromAFailedRestoreCountsItAsSaid() = runComposeUiTest {
    val files = FakeRestoreFiles()
    val viewModel = show(files)
    viewModel.restore()
    scope.runCurrent()
    files.endRestore(RestoreResult.NothingRestored)
    scope.runCurrent()

    swipeBack()

    assertEquals(0, timesPopped)
    assertEquals(RestoreExit.Back, viewModel.exit)
    assertEquals(1, harness.notices.failuresSaid)
  }

  @Test
  fun closeAndRestoreIgnoreTapsUntilTheConfirmationHasArrived() = runComposeUiTest {
    val files = FakeRestoreFiles(password = "correct horse")
    val viewModel = show(files)
    viewModel.changePassword("correct horse")
    viewModel.openWithPassword()
    scope.runCurrent()
    advance(MID_CHANGE_MILLIS)

    onNodeWithContentDescription("Close").performClick()
    onNodeWithText("Restore").performClick()
    scope.runCurrent()
    assertNull(viewModel.exit)
    assertTrue(files.restored.isEmpty())

    advanceToTheEnd()
    onNodeWithText("Restore").performClick()
    scope.runCurrent()
    assertEquals(1, files.restored.size)
  }

  private inline fun <reified S : RestoreStep> assertBackPops(files: FakeRestoreFiles) = runComposeUiTest {
    assertIs<S>(show(files).step)

    swipeBack()

    assertEquals(1, timesPopped)
  }

  private fun ComposeUiTest.swipeBack() {
    advanceToTheEnd()
    backSwipe.allTheWay()
  }

  private fun ComposeUiTest.show(files: FakeRestoreFiles): RestoreBackupViewModel {
    val viewModel = with(scope) { harness.openPickedFile(files) }
    mainClock.autoAdvance = false
    setContent {
      backSwipe.Provide {
        ProvideScreenTitleFocus {
          TabsTheme {
            SystemBackHandler(isEnabled = true, onBack = { timesPopped++ })
            RestoreBackupScreen(
              viewModel = viewModel,
              fileChooser = harness.chooser,
              backupSaver = BackupSaveHarness(dispatcher).saver(),
              onLeave = {},
              onShowToday = {},
              onSaveBackupFirst = {},
            )
          }
        }
      }
    }
    advanceToTheEnd()
    return viewModel
  }
}
