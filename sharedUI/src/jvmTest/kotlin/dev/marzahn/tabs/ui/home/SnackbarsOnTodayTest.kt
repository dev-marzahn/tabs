package dev.marzahn.tabs.ui.home

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.dose.SNOOZE_FAILED
import dev.marzahn.tabs.ui.test.LONGER_THAN_ANY_PASSING_SNACKBAR_MS
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
import kotlinx.datetime.LocalTime
import kotlin.test.Test

private const val SNOOZED = "Reminder snoozed. It comes back at 08:42."
private const val REFILL_ADDED = "Refill added to Examplin. None left."
private const val BACKUP_SAVED = "Backup saved."

@OptIn(ExperimentalTestApi::class)
class SnackbarsOnTodayTest {
  private val tenPastEight = LocalTime(8, 10)

  @Test
  fun messagesThatGoByThemselvesShowOneAfterTheOtherOverAnOpenMessage() = todayWithSnackbarsTest { today ->
    today.changeMedicationWithoutReminders()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    today.addRefill()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    today.backup = BackupSave.Saved(hasPassword = false)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(REFILL_ADDED).assertIsDisplayed()
    onNodeWithText(BACKUP_SAVED).assertDoesNotExist()

    mainClock.advanceTimeUntil(LONGER_THAN_ANY_PASSING_SNACKBAR_MS) {
      onAllNodesWithText(BACKUP_SAVED).fetchSemanticsNodes().isNotEmpty()
    }
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(BACKUP_SAVED).assertIsDisplayed()
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(BACKUP_SAVED).assertDoesNotExist()
    onNodeWithText(CHANGED_WITHOUT_REMINDERS).assertIsDisplayed()
  }

  @Test
  fun aRefillsResultIsSaidOverAnOpenSnoozeFailure() = todayWithSnackbarsTest { today ->
    today.failToSnooze(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()

    today.addRefill()
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(REFILL_ADDED).assertIsDisplayed()

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailureIsStillSaidWhenAnotherReminderIsSnoozedRightAfterIt() =
    todayWithSnackbarsTest(dosesAt = listOf(eight, tenPastEight)) { today ->
      today.failToSnooze(eight)
      today.snooze(tenPastEight)

      mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
      onNodeWithText(SNOOZED).assertIsDisplayed()
      mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
      onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
    }
}
