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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BackupSaverTest {
  private val dispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSaveCutShortDeletesWhatItWroteAndTellsWhatIsLost() = runTest(dispatcher) {
    val newFile = FakeDestination(size = 0)
    assertEquals(BackupSave.NotSaved(replacedFileIsGone = false, fileLeft = null), fail(FailAt.Writing, newFile))
    assertFalse(newFile.exists)

    val olderFile = FakeDestination(size = 500)
    assertEquals(BackupSave.NotSaved(replacedFileIsGone = true, fileLeft = null), fail(FailAt.Writing, olderFile))
    assertFalse(olderFile.exists)

    assertEquals(
      BackupSave.NotSaved(replacedFileIsGone = false, fileLeft = FileLeft.Incomplete),
      fail(FailAt.Writing, FakeDestination(size = null, canDelete = false)),
    )
  }

  @Test
  fun aSaveThatFailsBeforeWritingDeletesOnlyAFileKnownToBeEmpty() = runTest(dispatcher) {
    val emptyFile = FakeDestination(size = 0)
    assertEquals(BackupSave.NotSaved(replacedFileIsGone = false, fileLeft = null), fail(FailAt.Copying, emptyFile))
    assertFalse(emptyFile.exists)

    val olderFile = FakeDestination(size = 500)
    assertEquals(BackupSave.NotSaved(replacedFileIsGone = false, fileLeft = null), fail(FailAt.Copying, olderFile))
    assertTrue(olderFile.exists)

    val fileOfUnknownSize = FakeDestination(size = null)
    assertEquals(
      BackupSave.NotSaved(replacedFileIsGone = false, fileLeft = FileLeft.MaybeOlder),
      fail(FailAt.Copying, fileOfUnknownSize),
    )
    assertTrue(fileOfUnknownSize.exists)
  }

  context(scope: TestScope)
  private fun fail(failAt: FailAt, destination: FakeDestination): BackupSave {
    val saver = BackupSaver(FakeBackupFiles().also { it.failAt = failAt })
    saver.start(SaveBackupForm(choice = PasswordChoice.NoPassword), destination)
    scope.runCurrent()
    return saver.save.value
  }
}
