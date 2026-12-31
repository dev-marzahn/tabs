package dev.marzahn.tabs.ui.home

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.marzahn.tabs.logic.backup.DataInTabs
import dev.marzahn.tabs.logic.backup.RestoreFailure
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.backup.FileLeft
import dev.marzahn.tabs.ui.backup.SaveRemains
import dev.marzahn.tabs.ui.dose.SNOOZE_FAILED
import dev.marzahn.tabs.ui.test.LONGER_THAN_ANY_PASSING_SNACKBAR_MS
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
import kotlin.test.Test

private const val SAVE_FAILED = "Couldn't save that change. Try again."
private const val BACKUP_NOT_SAVED = "No backup was saved. " +
  "An incomplete file may be left where you chose to save it. Delete it, then try again."
private const val BACKUP_CUT_OFF = "Tabs was closed, so no backup was saved. " +
  "An incomplete file may be left where you chose to save it. Delete it, then try again."
private const val NOTHING_RESTORED = "Nothing was restored. Everything in Tabs is as it was, reminders included. " +
  "The phone's storage may be full. Free some space, then use “Restore a backup” again."
private const val RESTORED_WITHOUT_REMINDERS =
  "Backup restored, but Tabs couldn't set its reminders. Its doses still appear here."
private const val ADDED_WITHOUT_REMINDER =
  "Samplex added, but Tabs couldn't set its reminder. Its doses still appear here."

@OptIn(ExperimentalTestApi::class)
class SaveErrorOverOpenMessageTest {
  @Test
  fun aSaveErrorIsSaidAtOnceOverAFailedSnooze() = todayWithSnackbarsTest { today ->
    today.failToSnooze(eight)
    assertSaveErrorIsSaidOver(SNOOZE_FAILED, today)
    assertStaysOpen(SNOOZE_FAILED)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverAFailedBackup() = todayWithSnackbarsTest { today ->
    today.backup = BackupSave.NotSaved(SaveRemains(fileLeft = FileLeft.Incomplete))
    assertSaveErrorIsSaidOver(BACKUP_NOT_SAVED, today)
    assertStaysOpen(BACKUP_NOT_SAVED)
    assertCloses(BACKUP_NOT_SAVED)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverABackupThatWasCutOff() = todayWithSnackbarsTest { today ->
    today.backup = BackupSave.FromBeforeStop(BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.Incomplete)))
    assertSaveErrorIsSaidOver(BACKUP_CUT_OFF, today)
    assertStaysOpen(BACKUP_CUT_OFF)
    assertCloses(BACKUP_CUT_OFF)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverAFailedRestore() = todayWithSnackbarsTest { today ->
    today.restoredReminders = RestoredRemindersNotice.NothingRestored(RestoreFailure())
    assertSaveErrorIsSaidOver(NOTHING_RESTORED, today)
    assertStaysOpen(NOTHING_RESTORED)
    assertCloses(NOTHING_RESTORED)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverARestoreWithoutReminders() = todayWithSnackbarsTest { today ->
    today.restoredReminders = RestoredRemindersNotice.NotSet(DataInTabs.Restored)
    assertSaveErrorIsSaidOver(RESTORED_WITHOUT_REMINDERS, today)
    assertStaysOpen(RESTORED_WITHOUT_REMINDERS)
    assertTryAgainSays("Reminders set.", insteadOf = RESTORED_WITHOUT_REMINDERS)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverANewMedicationWithoutItsReminder() = todayWithSnackbarsTest { today ->
    today.addedMedications.post("Samplex", nextDoseAt = null, reminderScheduled = false)
    assertSaveErrorIsSaidOver(ADDED_WITHOUT_REMINDER, today)
    assertStaysOpen(ADDED_WITHOUT_REMINDER)
    assertTryAgainSays("Samplex added.", insteadOf = ADDED_WITHOUT_REMINDER)
  }

  @Test
  fun aSaveErrorIsSaidAtOnceOverAChangedMedicationWithoutReminders() = todayWithSnackbarsTest { today ->
    today.changeMedicationWithoutReminders()
    assertSaveErrorIsSaidOver(CHANGED_WITHOUT_REMINDERS, today)
    assertStaysOpen(CHANGED_WITHOUT_REMINDERS)
    assertTryAgainSays("Examplin saved.", insteadOf = CHANGED_WITHOUT_REMINDERS)
  }

  @Test
  fun aMessageWithTryAgainStillClosesAfterASaveError() = todayWithSnackbarsTest { today ->
    today.changeMedicationWithoutReminders()
    assertSaveErrorIsSaidOver(CHANGED_WITHOUT_REMINDERS, today)
    assertCloses(CHANGED_WITHOUT_REMINDERS)
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertSaveErrorIsSaidOver(openMessage: String, today: TodayWithSnackbars) {
  mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  onNodeWithText(openMessage).assertIsDisplayed()

  today.failToSkip(eight)
  mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  onNodeWithText(SAVE_FAILED).assertIsDisplayed()

  mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
  onNodeWithText(SAVE_FAILED).assertDoesNotExist()
  onNodeWithText(openMessage).assertIsDisplayed()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertStaysOpen(openMessage: String) {
  mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
  onNodeWithText(openMessage).assertIsDisplayed()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertCloses(openMessage: String) {
  onNodeWithContentDescription("Dismiss").performClick()
  mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  onNodeWithText(openMessage).assertDoesNotExist()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertTryAgainSays(result: String, insteadOf: String) {
  onNodeWithText("Try again").performClick()
  mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
  onNodeWithText(result).assertIsDisplayed()

  mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
  onNodeWithText(result).assertDoesNotExist()
  onNodeWithText(insteadOf).assertDoesNotExist()
}
