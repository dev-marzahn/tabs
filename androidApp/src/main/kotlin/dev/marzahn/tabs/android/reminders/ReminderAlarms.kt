package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class ReminderAlarms(
  private val doses: Lazy<Doses>,
  private val stateStore: ReminderStateStore,
  private val alarmGateway: ReminderAlarmGateway,
  private val reconciler: ReminderReconciler,
  private val reset: RestoreReset,
) {
  suspend fun showDueSince(scheduledFireAt: Instant?, now: Instant, zone: TimeZone) {
    val updated = reconciler.processDue(
      reminders = stateStore.readAll(),
      now = now,
      zone = zone,
      nextRepeatAt = truncateToMinute(now) + ReminderCoordinator.REPEAT_INTERVAL,
    )
    val newlyFired = reconciler.fireNewlyDue(
      trackedDueAts = updated.map { it.dueAt }.toSet(),
      scheduledFireAt = scheduledFireAt,
      now = now,
      zone = zone,
    )
    saveAndSchedule(updated + newlyFired, now, zone)
  }

  suspend fun showHeldBack(now: Instant, zone: TimeZone) {
    val heldBackSince = stateStore.readNextAlarm()?.takeIf { it <= now }
    if (heldBackSince != null) showDueSince(heldBackSince, now, zone)
  }

  suspend fun saveAndSchedule(
    activeReminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    nextScheduledFrom: Instant = truncateToMinute(now) + 1.minutes,
  ) {
    stateStore.writeAll(activeReminders)
    val activeDueAts = activeReminders.mapTo(mutableSetOf()) { it.dueAt }
    val nextScheduled = doses.value.upcomingGroups(from = nextScheduledFrom, zone = zone)
      .firstOrNull { it.dueAt !in activeDueAts }
    val nextAlarm = (activeReminders.flatMap { triggerTimes(it, now, zone) } + listOfNotNull(nextScheduled?.fireAt))
      .minOrNull()
    if (nextAlarm != null) {
      alarmGateway.schedule(triggerAtMillis = nextAlarm.toEpochMilliseconds())
    } else {
      alarmGateway.cancel()
    }
    stateStore.writeNextAlarm(nextAlarm)
    reset.onRemindersSet(now)
  }

  private suspend fun triggerTimes(active: ActiveReminder, now: Instant, zone: TimeZone): List<Instant> {
    val missedAt = if (active.phase.isVisible) {
      doses.value.reminderDosesDue(active.dueAt, now, zone).earliestMissedAt()
    } else {
      null
    }
    return listOfNotNull(active.phase.nextTriggerAt, missedAt)
  }
}
