package dev.marzahn.tabs.ui.home

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.ui.backup.FileChoice
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
import kotlin.test.Test
import kotlin.test.assertEquals

private const val RESTORE = "Restore a backup"

@OptIn(ExperimentalTestApi::class)
class RestoreOfferTest {
  @Test
  fun aFilePickedOnEmptyTodayOpensTheRestoreWithTodayBehindIt() = todayWithSnackbarsTest(dosesAt = emptyList()) {
    val backStack = mutableListOf<NavKey>(Home)
    it.navigator.attach(backStack)

    tapRestore()
    it.filePicker.answerOpening(FileChoice.Closed)
    letItAppear()
    assertEquals(listOf<NavKey>(Home), backStack)

    tapRestore()
    it.filePicker.answerOpening(FileChoice.Chosen(BackupSource { "file".byteInputStream() }))
    letItAppear()
    assertEquals(listOf<NavKey>(Home, RestoreBackup), backStack)
  }

  @Test
  fun emptyTodaySaysThatNoAppCanChooseAFile() = todayWithSnackbarsTest(dosesAt = emptyList()) {
    tapRestore()
    it.filePicker.answerOpening(FileChoice.NoPicker)
    letItAppear()

    onNodeWithText("No app available to choose a file.").assertIsDisplayed()
  }

  @Test
  fun todayOffersNoRestoreOnceTabsHasAMedicationEvenAnArchivedOne() = todayWithSnackbarsTest {
    onNodeWithText(RESTORE).assertDoesNotExist()

    it.medications.archive(it.medications.getAll().single().id)
    letItAppear()

    onNodeWithText("archived", substring = true).assertExists()
    onNodeWithText(RESTORE).assertDoesNotExist()
  }

  private fun ComposeUiTest.tapRestore() {
    onNodeWithText(RESTORE).performScrollTo().performClick()
    letItAppear()
  }

  private fun ComposeUiTest.letItAppear() {
    waitForIdle()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    waitForIdle()
  }
}
