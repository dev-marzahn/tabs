package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.EditAction
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeKind
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNotice
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarCallbacks
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.dose.FailedAnswer
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import dev.marzahn.tabs.ui.stock.StockNotice
import dev.marzahn.tabs.ui.stock.StockNoticeHolder
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.test.TIME_TO_APPEAR_MS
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
import kotlin.test.assertIs

internal const val CHANGED_WITHOUT_REMINDERS =
  "Examplin saved, but Tabs couldn't set its reminders. Its doses still appear on Today."

internal val eight = LocalTime(8, 0)

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal fun todayWithSnackbarsTest(
  dosesAt: List<LocalTime> = listOf(eight),
  block: suspend ComposeUiTest.(TodayWithSnackbars) -> Unit,
) {
  Dispatchers.setMain(UnconfinedTestDispatcher())
  val now = LocalDateTime(2026, 12, 15, 8, 12).toInstant(TimeZone.UTC)
  val harness = homeTestHarness(TestScope(), now, TimeZone.UTC)
  try {
    runComposeUiTest {
      try {
        dosesAt.forEach { harness.addDailyMed("Examplin", listOf(ScheduleTime(it, Amount.parse("1")))) }
        val today = TodayWithSnackbars(harness)
        mainClock.autoAdvance = false
        today.showIn(this)
        mainClock.advanceTimeBy(TIME_TO_APPEAR_MS)
        block(today)
      } finally {
        harness.viewModelStore.clear()
      }
    }
  } finally {
    Dispatchers.resetMain()
  }
}

@OptIn(ExperimentalTestApi::class)
internal class TodayWithSnackbars(private val harness: HomeTestHarness) {
  private val viewModel = harness.createViewModel()
  private val stockNotices = StockNoticeHolder()
  private val changedMedications = EditMedicationNoticeHolder()
  private val notices = module {
    single { stockNotices }
    single { changedMedications }
    single<ReminderScheduler> { FakeReminderScheduler() }
  }
  val navigator = harness.navigator
  val filePicker = harness.filePicker
  val medications = harness.medications
  val doseSheet = viewModel.doseSheet
  val addedMedications = SavedMedicationNoticeHolder()
  var backup by mutableStateOf<BackupSave>(BackupSave.None)
  var restoredReminders by mutableStateOf<RestoredRemindersNotice?>(null)

  fun showIn(test: ComposeUiTest) = test.setContent {
    val uiState by viewModel.uiState.collectAsState()
    val unread by harness.snooze.notices.unread.collectAsState()
    val added by addedMedications.notice.collectAsState()
    val failed by harness.failedAnswers.unsaid.collectAsState()
    ProvideScreenTitleFocus(notices) {
      TabsTheme {
        HomeScreenContent(
          uiState = uiState,
          is24Hour = true,
          onAddMedication = {},
          topBarNavigation = TodayTopBarNavigation({}, {}, {}),
          listNavigation = TodayListNavigation({}, {}, {}),
          noticeActions = NoticeActions({}, {}, {}),
          onRestoreBackup = viewModel::chooseFileToRestore,
          doseSheet = doseSheet,
          onShowTop = null,
          notices = snackbarNotices(unread, added, failed),
        )
      }
    }
  }

  fun failToSnooze(time: LocalTime) {
    harness.snooze.reminderSnooze.failure = IllegalStateException("no alarm")
    snooze(time)
    harness.snooze.reminderSnooze.failure = null
  }

  fun snooze(time: LocalTime) {
    val dose = openSheetOfDoseAt(time).dose
    doseSheet.confirmSnooze(SnoozeRequest(dose.scheduledAt, setOf(dose.ref)))
  }

  fun failToSkip(time: LocalTime) {
    harness.intakeDao.writeFailure = IllegalStateException("disk full")
    openSheetOfDoseAt(time)
    doseSheet.confirmSkip()
  }

  suspend fun addRefill() =
    stockNotices.post(StockNotice.RefillAddedFromToday(harness.medications.getAll().single(), StockLevel.NoneLeft))

  fun changeMedicationWithoutReminders() {
    changedMedications.post(
      EditMedicationNoticeKind.ChangedReminders(EditAction.Saved, "Examplin", remindersUpdated = false),
    )
    changedMedications.moveToToday()
  }

  private fun snackbarNotices(
    unread: List<SnoozeNotice>,
    added: SavedMedicationNotice?,
    failed: List<FailedAnswer>,
  ) = HomeSnackbarNotices(
    saved = added,
    savedCallbacks = SavedMedicationSnackbarCallbacks(
      onRetryReminder = { true },
      onRetrySucceeded = addedMedications::markReminderScheduled,
      onAnswered = addedMedications::consume,
    ),
    intake = null,
    onIntakeConsume = {},
    backup = backup,
    onBackupAcknowledge = { backup = BackupSave.None },
    restoreFileChooser = harness.restoreFileChooser,
    restoredReminders = restoredReminders,
    onRetryRestoredReminders = {
      restoredReminders = RestoredRemindersNotice.SetByRetry
      true
    },
    onDismissRestoredReminders = { restoredReminders = null },
    unreadSnoozes = unread,
    onAcknowledgeSnooze = harness.snooze.notices::acknowledge,
    failedAnswers = failed,
    onFailedAnswersSaid = harness.failedAnswers::markAsSaid,
  )

  suspend fun failToSaveOnAClosedScreen(time: LocalTime) {
    val dose = doseAt(time).dose
    val failure = harness.failedAnswers.failureIfNotSaved(dose.scheduledAt, listOf(dose.ref), harness.clock.now)
    harness.failedAnswers.post(failure)
  }

  fun post(snoozeResult: SnoozeResult) = harness.snooze.notices.post(doseAt(eight).dose.scheduledAt, snoozeResult)

  fun openSheetOfDoseAt(time: LocalTime): HomeDoseItem = doseAt(time).also(doseSheet::open)

  private fun doseAt(time: LocalTime): HomeDoseItem {
    val schedule = assertIs<HomeBody.Schedule>(assertIs<HomeUiState.Content>(viewModel.uiState.value).body)
    return schedule.groups.flatMap { it.doses }.single { it.dose.scheduledAt.time == time }
  }
}
