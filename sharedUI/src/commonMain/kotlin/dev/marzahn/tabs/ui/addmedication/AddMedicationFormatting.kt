package dev.marzahn.tabs.ui.addmedication

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_am
import dev.marzahn.tabs.ui.resources.add_medication_date_day_month_format
import dev.marzahn.tabs.ui.resources.add_medication_date_field_format
import dev.marzahn.tabs.ui.resources.add_medication_month_apr
import dev.marzahn.tabs.ui.resources.add_medication_month_aug
import dev.marzahn.tabs.ui.resources.add_medication_month_dec
import dev.marzahn.tabs.ui.resources.add_medication_month_feb
import dev.marzahn.tabs.ui.resources.add_medication_month_jan
import dev.marzahn.tabs.ui.resources.add_medication_month_jul
import dev.marzahn.tabs.ui.resources.add_medication_month_jun
import dev.marzahn.tabs.ui.resources.add_medication_month_mar
import dev.marzahn.tabs.ui.resources.add_medication_month_may
import dev.marzahn.tabs.ui.resources.add_medication_month_nov
import dev.marzahn.tabs.ui.resources.add_medication_month_oct
import dev.marzahn.tabs.ui.resources.add_medication_month_sep
import dev.marzahn.tabs.ui.resources.add_medication_month_short_apr
import dev.marzahn.tabs.ui.resources.add_medication_month_short_aug
import dev.marzahn.tabs.ui.resources.add_medication_month_short_dec
import dev.marzahn.tabs.ui.resources.add_medication_month_short_feb
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jan
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jul
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jun
import dev.marzahn.tabs.ui.resources.add_medication_month_short_mar
import dev.marzahn.tabs.ui.resources.add_medication_month_short_may
import dev.marzahn.tabs.ui.resources.add_medication_month_short_nov
import dev.marzahn.tabs.ui.resources.add_medication_month_short_oct
import dev.marzahn.tabs.ui.resources.add_medication_month_short_sep
import dev.marzahn.tabs.ui.resources.add_medication_pm
import dev.marzahn.tabs.ui.resources.add_medication_saved_date
import dev.marzahn.tabs.ui.resources.add_medication_saved_no_next
import dev.marzahn.tabs.ui.resources.add_medication_saved_reminder_failed
import dev.marzahn.tabs.ui.resources.add_medication_saved_retry
import dev.marzahn.tabs.ui.resources.add_medication_saved_today
import dev.marzahn.tabs.ui.resources.add_medication_saved_tomorrow
import dev.marzahn.tabs.ui.resources.add_medication_saved_weekday
import dev.marzahn.tabs.ui.resources.add_medication_time_12h_format
import dev.marzahn.tabs.ui.resources.add_medication_time_24h_format
import dev.marzahn.tabs.ui.resources.add_medication_weekday_fri
import dev.marzahn.tabs.ui.resources.add_medication_weekday_mon
import dev.marzahn.tabs.ui.resources.add_medication_weekday_sat
import dev.marzahn.tabs.ui.resources.add_medication_weekday_sun
import dev.marzahn.tabs.ui.resources.add_medication_weekday_thu
import dev.marzahn.tabs.ui.resources.add_medication_weekday_tue
import dev.marzahn.tabs.ui.resources.add_medication_weekday_wed
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DAYS_IN_WEEK = 7
private const val HOURS_IN_HALF_DAY = 12
private const val TWO_DIGITS = 2

internal data class ClockTimeParts(
  val hour: String,
  val minute: String,
  val isPm: Boolean,
)

internal fun clockTimeParts(time: LocalTime, is24Hour: Boolean): ClockTimeParts {
  val minute = time.minute.toString().padStart(TWO_DIGITS, '0')
  return if (is24Hour) {
    ClockTimeParts(
      hour = time.hour.toString().padStart(TWO_DIGITS, '0'),
      minute = minute,
      isPm = time.hour >= HOURS_IN_HALF_DAY,
    )
  } else {
    val hour12 = when (val remainder = time.hour % HOURS_IN_HALF_DAY) {
      0 -> HOURS_IN_HALF_DAY
      else -> remainder
    }
    ClockTimeParts(
      hour = hour12.toString(),
      minute = minute,
      isPm = time.hour >= HOURS_IN_HALF_DAY,
    )
  }
}

@Composable
internal fun formatFieldDate(date: LocalDate): String = stringResource(
  Res.string.add_medication_date_field_format,
  date.day,
  stringResource(shortMonthRes(date.month)),
  date.year,
)

@Composable
internal fun formatScheduleTime(time: LocalTime, is24Hour: Boolean): String {
  val parts = clockTimeParts(time, is24Hour)
  return if (is24Hour) {
    stringResource(Res.string.add_medication_time_24h_format, parts.hour, parts.minute)
  } else {
    val marker = stringResource(if (parts.isPm) Res.string.add_medication_pm else Res.string.add_medication_am)
    stringResource(Res.string.add_medication_time_12h_format, parts.hour.toInt(), parts.minute, marker)
  }
}

@Composable
internal fun formatSavedMedicationMessage(
  medicationName: String,
  nextDoseAt: LocalDateTime?,
  today: LocalDate,
  is24Hour: Boolean,
): String = if (nextDoseAt == null) {
  stringResource(Res.string.add_medication_saved_no_next, medicationName)
} else {
  formatSavedNextDoseMessage(medicationName, nextDoseAt, today, is24Hour)
}

@Composable
private fun formatSavedNextDoseMessage(
  medicationName: String,
  nextDoseAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): String {
  val formattedTime = formatScheduleTime(nextDoseAt.time, is24Hour)
  val nextDate = nextDoseAt.date
  val tomorrow = today.plus(1, DateTimeUnit.DAY)
  return when {
    nextDate == today -> stringResource(
      Res.string.add_medication_saved_today,
      medicationName,
      formattedTime,
    )
    nextDate == tomorrow -> stringResource(
      Res.string.add_medication_saved_tomorrow,
      medicationName,
      formattedTime,
    )
    today.daysUntil(nextDate) in 2 until DAYS_IN_WEEK -> stringResource(
      Res.string.add_medication_saved_weekday,
      medicationName,
      stringResource(fullWeekdayRes(nextDate.dayOfWeek)),
      formattedTime,
    )
    else -> {
      val formattedDate = stringResource(
        Res.string.add_medication_date_day_month_format,
        nextDate.day,
        stringResource(fullMonthRes(nextDate.month)),
      )
      stringResource(
        Res.string.add_medication_saved_date,
        medicationName,
        formattedDate,
        formattedTime,
      )
    }
  }
}

internal data class SavedSnackbarCopy(
  val savedMessage: String,
  val failedMessage: String,
  val retryLabel: String,
)

internal data class SavedSnackbarPrompt(
  val message: String,
  val actionLabel: String?,
  val withDismissAction: Boolean,
  val duration: SnackbarDuration,
)

internal data class SavedSnackbarCallbacks(
  val onRetryReminder: suspend () -> Boolean,
  val onRetrySucceeded: () -> Unit,
  val onAnswered: () -> Unit,
)

internal data class SavedMedicationSnackbarCallbacks(
  val onRetryReminder: suspend () -> Boolean,
  val onRetrySucceeded: (Long) -> Unit,
  val onAnswered: (Long) -> Unit,
)

internal suspend fun runSavedMedicationSnackbar(
  reminderScheduledInitially: Boolean,
  copy: SavedSnackbarCopy,
  show: suspend (SavedSnackbarPrompt) -> SnackbarResult,
  callbacks: SavedSnackbarCallbacks,
) {
  var reminderScheduled = reminderScheduledInitially
  while (true) {
    val prompt = if (reminderScheduled) {
      SavedSnackbarPrompt(
        message = copy.savedMessage,
        actionLabel = null,
        withDismissAction = false,
        duration = SnackbarDuration.Short,
      )
    } else {
      SavedSnackbarPrompt(
        message = copy.failedMessage,
        actionLabel = copy.retryLabel,
        withDismissAction = true,
        duration = SnackbarDuration.Indefinite,
      )
    }
    val result = show(prompt)
    if (!reminderScheduled && result == SnackbarResult.ActionPerformed) {
      reminderScheduled = callbacks.onRetryReminder()
      if (reminderScheduled) {
        callbacks.onRetrySucceeded()
      }
    } else {
      callbacks.onAnswered()
      break
    }
  }
}

@Composable
internal fun SavedMedicationSnackbarEffect(
  notice: SavedMedicationNotice?,
  today: LocalDate?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  callbacks: SavedMedicationSnackbarCallbacks,
) {
  val currentCallbacks by rememberUpdatedState(callbacks)
  val copy = if (notice != null && today != null) {
    SavedSnackbarCopy(
      savedMessage = formatSavedMedicationMessage(
        medicationName = notice.medicationName,
        nextDoseAt = notice.nextDoseAt,
        today = today,
        is24Hour = is24Hour,
      ),
      failedMessage = stringResource(
        Res.string.add_medication_saved_reminder_failed,
        notice.medicationName,
      ),
      retryLabel = stringResource(Res.string.add_medication_saved_retry),
    )
  } else {
    null
  }

  LaunchedEffect(notice?.id, copy != null) {
    if (notice == null || copy == null) return@LaunchedEffect
    runSavedMedicationSnackbar(
      reminderScheduledInitially = notice.reminderScheduled,
      copy = copy,
      show = { prompt ->
        snackbarHostState.showSnackbar(
          message = prompt.message,
          actionLabel = prompt.actionLabel,
          withDismissAction = prompt.withDismissAction,
          duration = prompt.duration,
        )
      },
      callbacks = SavedSnackbarCallbacks(
        onRetryReminder = { currentCallbacks.onRetryReminder() },
        onRetrySucceeded = { currentCallbacks.onRetrySucceeded(notice.id) },
        onAnswered = { currentCallbacks.onAnswered(notice.id) },
      ),
    )
  }
}

private fun shortMonthRes(month: Month): StringResource = when (month) {
  Month.JANUARY -> Res.string.add_medication_month_short_jan
  Month.FEBRUARY -> Res.string.add_medication_month_short_feb
  Month.MARCH -> Res.string.add_medication_month_short_mar
  Month.APRIL -> Res.string.add_medication_month_short_apr
  Month.MAY -> Res.string.add_medication_month_short_may
  Month.JUNE -> Res.string.add_medication_month_short_jun
  Month.JULY -> Res.string.add_medication_month_short_jul
  Month.AUGUST -> Res.string.add_medication_month_short_aug
  Month.SEPTEMBER -> Res.string.add_medication_month_short_sep
  Month.OCTOBER -> Res.string.add_medication_month_short_oct
  Month.NOVEMBER -> Res.string.add_medication_month_short_nov
  Month.DECEMBER -> Res.string.add_medication_month_short_dec
}

private fun fullMonthRes(month: Month): StringResource = when (month) {
  Month.JANUARY -> Res.string.add_medication_month_jan
  Month.FEBRUARY -> Res.string.add_medication_month_feb
  Month.MARCH -> Res.string.add_medication_month_mar
  Month.APRIL -> Res.string.add_medication_month_apr
  Month.MAY -> Res.string.add_medication_month_may
  Month.JUNE -> Res.string.add_medication_month_jun
  Month.JULY -> Res.string.add_medication_month_jul
  Month.AUGUST -> Res.string.add_medication_month_aug
  Month.SEPTEMBER -> Res.string.add_medication_month_sep
  Month.OCTOBER -> Res.string.add_medication_month_oct
  Month.NOVEMBER -> Res.string.add_medication_month_nov
  Month.DECEMBER -> Res.string.add_medication_month_dec
}

private fun fullWeekdayRes(day: DayOfWeek): StringResource = when (day) {
  DayOfWeek.MONDAY -> Res.string.add_medication_weekday_mon
  DayOfWeek.TUESDAY -> Res.string.add_medication_weekday_tue
  DayOfWeek.WEDNESDAY -> Res.string.add_medication_weekday_wed
  DayOfWeek.THURSDAY -> Res.string.add_medication_weekday_thu
  DayOfWeek.FRIDAY -> Res.string.add_medication_weekday_fri
  DayOfWeek.SATURDAY -> Res.string.add_medication_weekday_sat
  DayOfWeek.SUNDAY -> Res.string.add_medication_weekday_sun
}
