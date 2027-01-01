package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.ui.common.NextDoseMessageResources
import dev.marzahn.tabs.ui.common.ReminderSnackbarCallbacks
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.formatNextDoseMessage
import dev.marzahn.tabs.ui.common.runReminderSnackbar
import dev.marzahn.tabs.ui.common.showReminderSnackbar
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_retry
import dev.marzahn.tabs.ui.resources.edit_medication_archived
import dev.marzahn.tabs.ui.resources.edit_medication_archived_reminder_failed
import dev.marzahn.tabs.ui.resources.edit_medication_deleted
import dev.marzahn.tabs.ui.resources.edit_medication_deleted_reminder_failed
import dev.marzahn.tabs.ui.resources.edit_medication_gone
import dev.marzahn.tabs.ui.resources.edit_medication_saved_date
import dev.marzahn.tabs.ui.resources.edit_medication_saved_no_next
import dev.marzahn.tabs.ui.resources.edit_medication_saved_reminder_failed
import dev.marzahn.tabs.ui.resources.edit_medication_saved_today
import dev.marzahn.tabs.ui.resources.edit_medication_saved_tomorrow
import dev.marzahn.tabs.ui.resources.edit_medication_saved_weekday
import kotlin.time.Clock
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val EditedNextDoseResources = NextDoseMessageResources(
  today = Res.string.edit_medication_saved_today,
  tomorrow = Res.string.edit_medication_saved_tomorrow,
  weekday = Res.string.edit_medication_saved_weekday,
  date = Res.string.edit_medication_saved_date,
)

@Composable
internal fun EditMedicationSnackbarEffect(
  screen: TabsRoute,
  snackbars: SnackbarLayers,
  is24Hour: Boolean,
  holder: EditMedicationNoticeHolder = koinInject(),
) {
  val queued by holder.notices.collectAsStateWithLifecycle()
  val notice = queued.firstOrNull { it.screen == screen } ?: return
  when (val kind = notice.kind) {
    EditMedicationNoticeKind.Gone -> {
      val message = stringResource(Res.string.edit_medication_gone)
      LaunchedEffect(notice.id, message) {
        snackbars.front.showSnackbar(message)
        holder.consume(notice.id)
      }
    }
    is EditMedicationNoticeKind.ChangedReminders ->
      ChangedRemindersSnackbar(notice.id, kind, holder, snackbars, is24Hour)
  }
}

@Composable
private fun ChangedRemindersSnackbar(
  noticeId: Long,
  kind: EditMedicationNoticeKind.ChangedReminders,
  holder: EditMedicationNoticeHolder,
  snackbars: SnackbarLayers,
  is24Hour: Boolean,
) {
  val scheduler = koinInject<ReminderScheduler>()
  val message = kind.successMessage(is24Hour)
  val failed = stringResource(kind.failedMessage, kind.medicationName)
  val retry = stringResource(Res.string.common_retry)
  LaunchedEffect(noticeId, failed, retry) {
    runReminderSnackbar(
      reminderScheduledInitially = kind.remindersUpdated,
      currentSuccessMessage = { message },
      failedMessage = failed,
      retryLabel = retry,
      show = snackbars::showReminderSnackbar,
      callbacks = ReminderSnackbarCallbacks(
        onRetryReminder = { scheduler.tryReschedule() },
        onRetrySucceeded = { holder.markRemindersUpdated(noticeId) },
        onFinished = { holder.consume(noticeId) },
      ),
    )
  }
}

private val EditMedicationNoticeKind.ChangedReminders.failedMessage
  get() = when (action) {
    EditAction.Saved -> Res.string.edit_medication_saved_reminder_failed
    EditAction.Archived -> Res.string.edit_medication_archived_reminder_failed
    EditAction.Deleted -> Res.string.edit_medication_deleted_reminder_failed
  }

@Composable
private fun EditMedicationNoticeKind.ChangedReminders.successMessage(is24Hour: Boolean): String = when (action) {
  EditAction.Archived -> stringResource(Res.string.edit_medication_archived, medicationName)
  EditAction.Deleted -> stringResource(Res.string.edit_medication_deleted, medicationName)
  EditAction.Saved -> savedMessage(is24Hour)
}

@Composable
private fun EditMedicationNoticeKind.ChangedReminders.savedMessage(is24Hour: Boolean): String {
  if (nextDoseAt == null) return stringResource(Res.string.edit_medication_saved_no_next, medicationName)
  val clock = koinInject<Clock>()
  val zone = koinInject<TimeZoneProvider>()
  return formatNextDoseMessage(
    medicationName, nextDoseAt, clock.now().toLocalDateTime(zone.current()).date, is24Hour, EditedNextDoseResources,
  )
}
