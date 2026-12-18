package dev.marzahn.tabs.ui.medications

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.NextDoseMessageResources
import dev.marzahn.tabs.ui.common.formatNextDoseMessage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.medications_restore_failed
import dev.marzahn.tabs.ui.resources.medications_restored_as_needed
import dev.marzahn.tabs.ui.resources.medications_restored_next_dose_unavailable
import dev.marzahn.tabs.ui.resources.medications_restored_date
import dev.marzahn.tabs.ui.resources.medications_restored_ended
import dev.marzahn.tabs.ui.resources.medications_restored_reminder_failed
import dev.marzahn.tabs.ui.resources.medications_restored_today
import dev.marzahn.tabs.ui.resources.medications_restored_tomorrow
import dev.marzahn.tabs.ui.resources.medications_restored_weekday
import org.jetbrains.compose.resources.stringResource

private val RestoreNextDoseResources = NextDoseMessageResources(
  today = Res.string.medications_restored_today,
  tomorrow = Res.string.medications_restored_tomorrow,
  weekday = Res.string.medications_restored_weekday,
  date = Res.string.medications_restored_date,
)

@Composable
fun formatRestoreMessage(notice: RestoreNotice, is24Hour: Boolean): String = when (val outcome = notice.outcome) {
  is RestoreOutcome.Scheduled -> formatNextDoseMessage(
    medicationName = notice.medicationName,
    nextDoseAt = outcome.nextDoseAt,
    today = notice.noticeDate,
    is24Hour = is24Hour,
    resources = RestoreNextDoseResources,
  )
  RestoreOutcome.ScheduleEnded -> stringResource(Res.string.medications_restored_ended, notice.medicationName)
  RestoreOutcome.AsNeeded -> stringResource(Res.string.medications_restored_as_needed, notice.medicationName)
  RestoreOutcome.ReminderFailed ->
    stringResource(Res.string.medications_restored_reminder_failed, notice.medicationName)
  RestoreOutcome.NextDoseUnavailable ->
    stringResource(Res.string.medications_restored_next_dose_unavailable, notice.medicationName)
  RestoreOutcome.RestoreFailed -> stringResource(Res.string.medications_restore_failed, notice.medicationName)
}
