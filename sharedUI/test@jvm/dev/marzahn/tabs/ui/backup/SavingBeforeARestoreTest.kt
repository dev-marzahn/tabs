package dev.marzahn.tabs.ui.backup

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SavingBeforeARestoreTest {
  private val dispatcher = UnconfinedTestDispatcher()
  private val tabs = TabsAroundARestore(dispatcher)
  private val files = tabs.files

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSavedBackupIsToldOnTheConfirmationWhichCanStillRestoreItsFile() = confirmationTest {
    openSaveForm()
    save()
    onNodeWithText("Backup saved.").assertIsDisplayed()
    assertConfirmationHoldsItsFile()

    tap("Replace")
    assertEquals(1, files.restored.size)
  }

  @Test
  fun everySaveFormClosedOrSwipedAwayLeavesTheConfirmationAsItWas() = confirmationTest {
    openSaveForm()
    close()
    assertConfirmationHoldsItsFile()

    openSaveForm()
    tabs.backSwipe.allTheWay()
    advanceToTheEnd()
    assertConfirmationHoldsItsFile()
  }

  @Test
  fun aFormThatWasOpenWhenTabsStoppedGoesToSettingsOnceSaved() = assertGoesToSettingsAfterAStop { save() }

  @Test
  fun aFormThatWasOpenWhenTabsStoppedGoesToSettingsOnceSwipedAway() =
    assertGoesToSettingsAfterAStop { tabs.backSwipe.allTheWay() }

  private fun assertGoesToSettingsAfterAStop(endForm: ComposeUiTest.() -> Unit) = confirmationTest {
    openSaveForm()
    tabs.stopAndReopen()

    endForm()
    advanceToTheEnd()

    assertEquals(listOf<NavKey>(Home, Settings), tabs.backStack)
    assertTrue(files.restored.isEmpty())
  }

  @Test
  fun aRestoreStartedAfterAStopOutlivesItsSaveForm() = confirmationTest {
    openSaveForm()
    tabs.stopAndReopen()
    close()
    assertEquals(listOf<NavKey>(Home, Settings), tabs.backStack)

    tabs.pickBackup()
    advanceToTheEnd()
    openSaveForm()
    close()

    onNodeWithText("Restore this backup?").assertExists()
  }

  private fun confirmationTest(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
    tabs.addMedication()
    mainClock.autoAdvance = false
    setContent { tabs.Screens() }
    tabs.pickBackup()
    advanceToTheEnd()
    block()
  }

  private fun ComposeUiTest.save() {
    tap("No password")
    tap("Choose where to save")
    tabs.pickWhereToSave()
    advanceToTheEnd()
  }

  private fun ComposeUiTest.assertConfirmationHoldsItsFile() {
    onNodeWithText("Restore this backup?").assertExists()
    assertEquals(1, files.openedFiles.size)
    assertTrue(files.closed.isEmpty())
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.openSaveForm() {
  onNodeWithText("Save a backup first").performScrollTo()
  tap("Save a backup first")
  onNodeWithText("Choose where to save").assertExists()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.tap(text: String) {
  onNodeWithText(text).performClick()
  advanceToTheEnd()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.close() {
  onNodeWithContentDescription("Close").performClick()
  advanceToTheEnd()
}
