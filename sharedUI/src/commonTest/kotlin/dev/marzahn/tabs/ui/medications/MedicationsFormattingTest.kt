package dev.marzahn.tabs.ui.medications

import androidx.compose.material3.SnackbarResult
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.common.NextDoseWhen
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.ReminderSnackbarPrompt
import dev.marzahn.tabs.ui.common.classifyNextDoseWhen
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class MedicationsFormattingTest {
  private val englishStrings = ScheduleSummaryStrings(
    asNeeded = "As needed",
    everyDay = "every day",
    everyNDays = { days -> if (days == 1) "every day" else "every $days days" },
    weekdayShort = { day ->
      when (day) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
      }
    },
    listSeparator = ", ",
    pair = { first, second -> "$first and $second" },
    amountAtTimes = { amount, times -> "$amount at $times" },
    summary = { times, pattern -> "$times · $pattern" },
  )

  @Test
  fun uniformAmountScheduleFormatsIn24And12HourModes() {
    val schedule = sampleSchedule(
      times = listOf(
        ScheduleTime(LocalTime(18, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
      ),
    )

    assertEquals(
      "½ tablet at 08:00 and 18:00 · every day",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.Scheduled(schedule),
        unit = "tablet",
        is24Hour = true,
        strings = englishStrings,
      ),
    )
    assertEquals(
      "½ tablet at 8:00\u00A0am and 6:00\u00A0pm · every day",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.Scheduled(schedule),
        unit = "tablet",
        is24Hour = false,
        strings = englishStrings,
      ),
    )
  }

  @Test
  fun weekdayScheduleOrdersDaysMondayThroughSundayInSummary() {
    val schedule = sampleSchedule(
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)),
    )

    assertEquals(
      "1 capsule at 08:00 · Mon, Thu",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.Scheduled(schedule),
        unit = "capsule",
        is24Hour = true,
        strings = englishStrings,
      ),
    )
  }

  @Test
  fun perTimeAmountsAndIntervalAndThreeTimesFormatNaturally() {
    val perTime = sampleSchedule(
      times = listOf(
        ScheduleTime(LocalTime(20, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.EveryNDays(3),
    )
    val threeTimes = sampleSchedule(
      times = listOf(
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(14, 0), Amount.parse("1")),
      ),
    )

    assertEquals(
      "1 tablet at 08:00 and ½ tablet at 20:00 · every 3 days",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.Scheduled(perTime),
        unit = "tablet",
        is24Hour = true,
        strings = englishStrings,
      ),
    )
    assertEquals(
      "1 tablet at 08:00, 14:00 and 20:00 · every day",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.Scheduled(threeTimes),
        unit = "tablet",
        is24Hour = true,
        strings = englishStrings,
      ),
    )
    assertEquals(
      "As needed",
      formatScheduleSummary(
        schedule = ActiveMedicationSchedule.AsNeeded,
        unit = "tablet",
        is24Hour = true,
        strings = englishStrings,
      ),
    )
  }

  @Test
  fun nextDoseWhenClassifiesTodayTomorrowWeekdayAndLaterDate() {
    val today = LocalDate(2026, 12, 15)

    assertEquals(
      NextDoseWhen.Today("21:00"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 15, 21, 0), today, is24Hour = true),
    )
    assertEquals(
      NextDoseWhen.Tomorrow("08:00"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 16, 8, 0), today, is24Hour = true),
    )
    assertEquals(
      NextDoseWhen.Weekday(DayOfWeek.THURSDAY, "08:00"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 17, 8, 0), today, is24Hour = true),
    )
    assertEquals(
      NextDoseWhen.Date(LocalDate(2027, 1, 4), "8:00\u00A0am"),
      classifyNextDoseWhen(LocalDateTime(2027, 1, 4, 8, 0), today, is24Hour = false),
    )
  }

  @Test
  fun reminderSnackbarShowsSuccessWhenRemindersSucceeded() = runTest {
    val prompts = mutableListOf<ReminderSnackbarPrompt>()
    var finished = false

    runReminderSnackbar(
      reminderScheduledInitially = true,
      currentSuccessMessage = { "Placebrin restored. Its next dose is today at 21:00." },
      failedMessage = "Placebrin restored, but Tabs couldn't set its reminders. Its doses still appear on Today.",
      retryLabel = "Try again",
      show = { prompt ->
        prompts += prompt
        SnackbarResult.Dismissed
      },
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = { error("Retry must not run when reminders succeeded") },
        onFinished = { finished = true },
      ),
    )

    assertEquals(
      listOf<ReminderSnackbarPrompt>(
        ReminderSnackbarPrompt.Success("Placebrin restored. Its next dose is today at 21:00."),
      ),
      prompts,
    )
    assertTrue(finished)
  }

  @Test
  fun reminderSnackbarRetriesAndReadsUpdatedSuccessMessageOnRecovery() = runTest {
    val prompts = mutableListOf<ReminderSnackbarPrompt>()
    var retryAttempts = 0
    var successMessage = "Placebrin restored. Its next dose is today at 21:00."
    var finished = false
    val failedMessage =
      "Placebrin restored, but Tabs couldn't set its reminders. Its doses still appear on Today."

    runReminderSnackbar(
      reminderScheduledInitially = false,
      currentSuccessMessage = { successMessage },
      failedMessage = failedMessage,
      retryLabel = "Try again",
      show = { prompt ->
        prompts += prompt
        when (prompt) {
          is ReminderSnackbarPrompt.RetryableFailure -> SnackbarResult.ActionPerformed
          is ReminderSnackbarPrompt.Success -> SnackbarResult.Dismissed
        }
      },
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = {
          retryAttempts += 1
          if (retryAttempts >= 2) {
            successMessage = "Placebrin restored. Its next dose is tomorrow at 08:00."
            true
          } else {
            false
          }
        },
        onFinished = { finished = true },
      ),
    )

    assertEquals(
      listOf(
        ReminderSnackbarPrompt.RetryableFailure(failedMessage, "Try again"),
        ReminderSnackbarPrompt.RetryableFailure(failedMessage, "Try again"),
        ReminderSnackbarPrompt.Success("Placebrin restored. Its next dose is tomorrow at 08:00."),
      ),
      prompts,
    )
    assertTrue(finished)
  }

  @Test
  fun reminderSnackbarEndsWhenReminderFailureIsDismissed() = runTest {
    val prompts = mutableListOf<ReminderSnackbarPrompt>()
    var finished = false
    val failedMessage =
      "Placebrin restored, but Tabs couldn't set its reminders. Its doses still appear on Today."

    runReminderSnackbar(
      reminderScheduledInitially = false,
      currentSuccessMessage = { "Placebrin restored." },
      failedMessage = failedMessage,
      retryLabel = "Try again",
      show = { prompt ->
        prompts += prompt
        SnackbarResult.Dismissed
      },
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = { error("Retry must not run on dismiss") },
        onFinished = { finished = true },
      ),
    )

    assertEquals(
      listOf<ReminderSnackbarPrompt>(ReminderSnackbarPrompt.RetryableFailure(failedMessage, "Try again")),
      prompts,
    )
    assertTrue(finished)
  }

  private fun sampleSchedule(
    times: List<ScheduleTime>,
    dayPattern: DayPattern = DayPattern.Daily,
  ): Schedule = Schedule(
    id = 1L,
    medicationId = 1L,
    times = times,
    dayPattern = dayPattern,
    startDate = LocalDate(2026, 3, 1),
    endDate = null,
    effectiveFrom = Instant.parse("2026-03-01T00:00:00Z"),
  )
}
