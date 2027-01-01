package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.remindersWithDosesDueOrAhead
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private val LISTED_AHEAD = 7.days

internal class ReminderListKeeper(
  private val doses: Lazy<Doses>,
  private val reminderList: ReminderList,
) {
  suspend fun update(
    active: List<ActiveReminder>,
    nextAlarm: Instant?,
    notShownFrom: Instant,
    now: Instant,
    zone: TimeZone,
  ) {
    val phases = active.associate { it.dueAt to it.phase }
    val listed = remindersToList(notShownFrom, now, zone).map { reminder ->
      ListedReminder(
        dueAt = reminder.dueAt,
        dosesMissedAt = reminder.doses.map { it.missedAt.toLocalDateTime(zone) },
        status = phases[reminder.dueAt]?.toListedStatus() ?: reminder.statusWhenNotActive(notShownFrom),
      )
    }
    reminderList.write(ListedReminders(listed, nextAlarm))
  }

  private suspend fun remindersToList(notShownFrom: Instant, now: Instant, zone: TimeZone): List<ReminderGroup> {
    val soon = doses.value.remindersWithDosesDueOrAhead(now, until = now + LISTED_AHEAD, zone)
    val holdsTheNext = soon.any { it.fireAt >= notShownFrom }
    return if (holdsTheNext) soon else soon + listOfNotNull(doses.value.nextReminder(notShownFrom, zone))
  }
}

private fun ReminderPhase.toListedStatus(): ListedStatus = when (this) {
  is ReminderPhase.Repeating -> ListedStatus.Shown(nextRepeatAt)
  is ReminderPhase.Snoozed -> ListedStatus.Snoozed(wakeAt)
}

private fun ReminderGroup.statusWhenNotActive(notShownFrom: Instant): ListedStatus =
  if (fireAt >= notShownFrom) ListedStatus.NotShownYet else ListedStatus.StaysAway
