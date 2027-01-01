package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.backup.RestoreConfirmationStep
import dev.marzahn.tabs.ui.backup.RestoreStep
import dev.marzahn.tabs.ui.dose.DoseAnswerCallbacks
import dev.marzahn.tabs.ui.dose.DoseAnswerContent
import dev.marzahn.tabs.ui.dose.DoseAnswerContentState
import dev.marzahn.tabs.ui.dose.DoseAnswerItem
import dev.marzahn.tabs.ui.dose.DoseAnswerUiState
import dev.marzahn.tabs.ui.dose.DoseItemAnswer
import dev.marzahn.tabs.ui.home.RestoredRemindersNotice
import dev.marzahn.tabs.ui.home.RestoredRemindersSnackbarEffect
import dev.marzahn.tabs.ui.medications.ActiveMedicationItem
import dev.marzahn.tabs.ui.medications.ActiveMedicationSchedule
import dev.marzahn.tabs.ui.medications.formatScheduleSummary
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant

private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
private val savedAt = Instant.parse("2026-12-14T12:00:00Z")

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CountsInEveryPhoneLanguageTest {
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun countsReadRightInEnglish() = assertCountsReadRightOnAPhoneSetTo(Locale.UK)

  @Test
  fun aPhoneLanguageWithoutASingularKeepsTheEnglishOne() = assertCountsReadRightOnAPhoneSetTo(Locale.JAPAN)

  private fun assertCountsReadRightOnAPhoneSetTo(language: Locale) = runComposeUiTestOnAPhoneSetTo(language) {
    var count by mutableIntStateOf(1)
    setContent {
      ProvideScreenTitleFocus {
        TabsTheme { EveryCount(count) }
      }
    }

    listOf(
      "1 dose left to answer",
      "1 tablet at 08:00 · every day",
      "1 medication",
      "The medication in Tabs now, with its schedule and history, is replaced. " +
        "This can't be undone. To keep it, save a backup first.",
      "Backup restored with 1 medication.",
    ).forEach { onNodeWithText(it).assertExists() }

    count = 2

    listOf(
      "2 doses left to answer",
      "1 tablet at 08:00 · every 2 days",
      "2 medications, archived ones included",
      "The 2 medications in Tabs now, with their schedules and history, are replaced. " +
        "This can't be undone. To keep them, save a backup first.",
      "Backup restored with 2 medications.",
    ).forEach { onNodeWithText(it).assertExists() }
  }
}

@Composable
private fun EveryCount(count: Int) {
  val snackbars = remember { SnackbarHostState() }
  RestoredRemindersSnackbarEffect(
    notice = RestoredRemindersNotice.BackupRestored(count),
    snackbars = snackbars.asOnlyLayer(),
    onRetry = { true },
    onDismiss = {},
  )
  Box {
    DoseAnswerContent(dosesLeft(count), snoozeFailures = emptyList(), is24Hour = true, callbacks = noDoseAnswers)
    Text(formatScheduleSummary(medicationTakenEvery(days = count), is24Hour = true))
    RestoreConfirmationStep(
      step = RestoreStep.Confirming(backup = backupOf(count), savedAt = dueAt, medicationsInTabs = count),
      innerPadding = PaddingValues(),
      onSaveBackupFirst = {},
    )
    SnackbarHost(snackbars)
  }
}

private val noDoseAnswers = DoseAnswerCallbacks(
  onNavigateToToday = {},
  onToggleExpand = {},
  onOpenTimePicker = {},
  onDismissTimePicker = {},
  onConfirmTakenTime = { _, _ -> },
  onEditAmount = {},
  onConfirmAmount = { _, _ -> },
  onTake = {},
  onSkip = {},
  onTakeAll = {},
  onFailedAnswersSaid = {},
  onSnooze = {},
  onAcknowledgeSnoozeFailure = {},
)

private fun dosesLeft(count: Int) = DoseAnswerUiState(
  dueAt = dueAt,
  content = DoseAnswerContentState.Active(
    items = List(count) { index ->
      DoseAnswerItem(
        doseRef = DoseRef(scheduleId = index.toLong(), scheduledAt = dueAt),
        medicationId = index.toLong(),
        medicationTitle = "Samplex",
        form = MedicationForm.Tablet,
        unit = "tablet",
        scheduledAmount = Amount.parse("1"),
        effectiveAmount = Amount.parse("1"),
        answer = DoseItemAnswer.Unanswered,
        isExpanded = false,
      )
    },
    takenAt = dueAt.time,
    isTakenAtNow = true,
    isSnoozeOffered = true,
  ),
)

private fun medicationTakenEvery(days: Int) = ActiveMedicationItem(
  medication = Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet"),
  schedule = ActiveMedicationSchedule.Scheduled(
    Schedule(
      medicationId = 1,
      times = listOf(ScheduleTime(dueAt.time, Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(days),
      startDate = dueAt.date,
      effectiveFrom = savedAt,
    ),
  ),
  stockLevel = null,
  isStockLow = false,
)

private fun backupOf(medicationCount: Int) =
  OpenedBackup(savedAt = savedAt, medicationCount = medicationCount, databasePath = "", deleteCopy = {})
