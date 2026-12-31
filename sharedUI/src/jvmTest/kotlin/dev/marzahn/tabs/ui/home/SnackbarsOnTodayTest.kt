package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarCallbacks
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.dose.SNOOZE_FAILED
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import dev.marzahn.tabs.ui.stock.StockNotice
import dev.marzahn.tabs.ui.stock.StockNoticeHolder
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs

private const val SNOOZED = "Reminder snoozed. It comes back at 08:42."
private const val REFILL_ADDED = "Refill added to Examplin. None left."
private const val SAVE_FAILED = "Couldn't save that change. Try again."
private const val TIME_TO_APPEAR_MS = 1_000L
private const val LONGER_THAN_ANY_PASSING_SNACKBAR_MS = 30_000L

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SnackbarsOnTodayTest {
  private val eight = LocalTime(8, 0)
  private val tenPastEight = LocalTime(8, 10)
  private val now = LocalDateTime(2026, 12, 15, 8, 12).toInstant(TimeZone.UTC)
  private val harness = homeTestHarness(TestScope(), now, TimeZone.UTC)
  private val stockNotices = StockNoticeHolder()
  private val notices = module {
    single { stockNotices }
    single { EditMedicationNoticeHolder() }
  }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun anAnswerThatCouldNotBeSavedIsSaidAtOnceOverAnOpenSnoozeFailure() = todayTest {
    val today = showTodayWithDosesAt(eight)
    today.failToSnooze(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()

    harness.intakeDao.writeFailure = IllegalStateException("disk full")
    today.skip(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SAVE_FAILED).assertIsDisplayed()

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aRefillsResultIsSaidOverAnOpenSnoozeFailure() = todayTest {
    val today = showTodayWithDosesAt(eight)
    today.failToSnooze(eight)
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()

    stockNotices.post(StockNotice.RefillAddedFromToday(harness.medications.getAll().single(), StockLevel.NoneLeft))
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(REFILL_ADDED).assertIsDisplayed()

    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailureIsStillSaidWhenAnotherReminderIsSnoozedRightAfterIt() = todayTest {
    val today = showTodayWithDosesAt(eight, tenPastEight)

    today.failToSnooze(eight)
    today.snooze(tenPastEight)

    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    onNodeWithText(SNOOZED).assertIsDisplayed()
    mainClock.advanceTimeBy(LONGER_THAN_ANY_PASSING_SNACKBAR_MS)
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  private fun todayTest(block: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
    try {
      block()
    } finally {
      harness.viewModelStore.clear()
    }
  }

  private suspend fun ComposeUiTest.showTodayWithDosesAt(vararg times: LocalTime): HomeViewModel {
    times.forEach { harness.addDailyMed("Examplin", listOf(ScheduleTime(it, Amount.parse("1")))) }
    val viewModel = harness.createViewModel()
    mainClock.autoAdvance = false
    setContent {
      val uiState by viewModel.uiState.collectAsState()
      val unread by harness.snooze.notices.unread.collectAsState()
      ProvideScreenTitleFocus(notices) {
        TabsTheme {
          HomeScreenContent(
            uiState = uiState,
            is24Hour = true,
            onAddMedication = {},
            topBarNavigation = TodayTopBarNavigation({}, {}, {}),
            listNavigation = TodayListNavigation({}, {}, {}),
            noticeActions = NoticeActions({}, {}, {}),
            doseSheet = viewModel.doseSheet,
            onShowTop = null,
            notices = onlySnoozes(unread),
          )
        }
      }
    }
    mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
    return viewModel
  }

  private fun onlySnoozes(unread: List<SnoozeNotice>) = HomeSnackbarNotices(
    saved = null,
    savedCallbacks = SavedMedicationSnackbarCallbacks({ true }, {}, {}),
    intake = null,
    onIntakeConsume = {},
    backup = BackupSave.None,
    onBackupAcknowledge = {},
    restoredReminders = null,
    onRetryRestoredReminders = { true },
    onDismissRestoredReminders = {},
    unreadSnoozes = unread,
    onAcknowledgeSnooze = harness.snooze.notices::acknowledge,
  )

  private fun HomeViewModel.failToSnooze(time: LocalTime) {
    harness.snooze.reminderSnooze.failure = IllegalStateException("no alarm")
    snooze(time)
    harness.snooze.reminderSnooze.failure = null
  }

  private fun HomeViewModel.snooze(time: LocalTime) {
    val dose = openSheetOfDoseAt(time).dose
    doseSheet.confirmSnooze(SnoozeRequest(dose.scheduledAt, setOf(dose.ref)))
  }

  private fun HomeViewModel.skip(time: LocalTime) {
    openSheetOfDoseAt(time)
    doseSheet.confirmSkip()
  }
}

private fun HomeViewModel.openSheetOfDoseAt(time: LocalTime): HomeDoseItem {
  val schedule = assertIs<HomeBody.Schedule>(assertIs<HomeUiState.Content>(uiState.value).body)
  val item = schedule.groups.flatMap { it.doses }.single { it.dose.scheduledAt.time == time }
  doseSheet.open(item)
  return item
}
