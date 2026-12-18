package dev.marzahn.tabs.ui.addmedication

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.ui.common.NextDoseMessageResources
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.formatNextDoseMessage
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_saved_as_needed
import dev.marzahn.tabs.ui.resources.add_medication_saved_date
import dev.marzahn.tabs.ui.resources.add_medication_saved_no_next
import dev.marzahn.tabs.ui.resources.add_medication_saved_reminder_failed
import dev.marzahn.tabs.ui.resources.add_medication_saved_today
import dev.marzahn.tabs.ui.resources.add_medication_saved_tomorrow
import dev.marzahn.tabs.ui.resources.add_medication_saved_weekday
import dev.marzahn.tabs.ui.resources.common_retry
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

private val SavedNextDoseResources = NextDoseMessageResources(
  today = Res.string.add_medication_saved_today,
  tomorrow = Res.string.add_medication_saved_tomorrow,
  weekday = Res.string.add_medication_saved_weekday,
  date = Res.string.add_medication_saved_date,
)

@Composable
internal fun formatSavedMedicationMessage(
  medicationName: String,
  nextDoseAt: LocalDateTime?,
  today: LocalDate,
  is24Hour: Boolean,
): String = if (nextDoseAt == null) {
  stringResource(Res.string.add_medication_saved_no_next, medicationName)
} else {
  formatNextDoseMessage(
    medicationName = medicationName,
    nextDoseAt = nextDoseAt,
    today = today,
    is24Hour = is24Hour,
    resources = SavedNextDoseResources,
  )
}

internal data class SavedMedicationSnackbarCallbacks(
  val onRetryReminder: suspend () -> Boolean,
  val onRetrySucceeded: (Long) -> Unit,
  val onAnswered: (Long) -> Unit,
)

@Composable
internal fun SavedMedicationSnackbarEffect(
  notice: SavedMedicationNotice?,
  today: LocalDate?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  callbacks: SavedMedicationSnackbarCallbacks,
) {
  val currentCallbacks by rememberUpdatedState(callbacks)
  val savedMessage = if (notice?.isAsNeeded == true) {
    stringResource(Res.string.add_medication_saved_as_needed, notice.medicationName)
  } else if (notice != null && today != null) {
    formatSavedMedicationMessage(
      medicationName = notice.medicationName,
      nextDoseAt = notice.nextDoseAt,
      today = today,
      is24Hour = is24Hour,
    )
  } else {
    null
  }
  val failedMessage = notice?.let {
    stringResource(Res.string.add_medication_saved_reminder_failed, it.medicationName)
  }
  val retryLabel = stringResource(Res.string.common_retry)
  val currentSavedMessage by rememberUpdatedState(savedMessage)

  LaunchedEffect(notice?.id, savedMessage != null) {
    val activeNotice = notice ?: return@LaunchedEffect
    val initialSaved = savedMessage ?: return@LaunchedEffect
    val initialFailed = failedMessage ?: return@LaunchedEffect
    runReminderSnackbar(
      reminderScheduledInitially = activeNotice.reminderScheduled,
      currentSuccessMessage = { currentSavedMessage ?: initialSaved },
      failedMessage = initialFailed,
      retryLabel = retryLabel,
      show = snackbarHostState::showReminderSnackbar,
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = { currentCallbacks.onRetryReminder() },
        onRetrySucceeded = { currentCallbacks.onRetrySucceeded(activeNotice.id) },
        onFinished = { currentCallbacks.onAnswered(activeNotice.id) },
      ),
    )
  }
}
