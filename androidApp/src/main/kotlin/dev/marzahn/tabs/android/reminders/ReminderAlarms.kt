package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class ReminderAlarms(
  private val doses: Lazy<Doses>,
  private val stateStore: ReminderStateStore,
  private val alarmGateway: ReminderAlarmGateway,
  private val reconciler: ReminderReconciler,
  private val reset: RestoreReset,
  private val listKeeper: ReminderListKeeper,
) {
  suspend fun reschedule(now: Instant, zone: TimeZone) {
    val passedAlarm = passedAlarm(now)
    if (passedAlarm != null) showDueSince(passedAlarm, now, zone) else catchUp(now, zone)
  }

  suspend fun rescheduleUnlessAlarmPassed(now: Instant, zone: TimeZone) {
    if (passedAlarm(now) == null) catchUp(now, zone)
  }

  suspend fun catchUp(now: Instant, zone: TimeZone) =
    saveAndSchedule(processTracked(now, zone, Repost.Always), now, zone, nextScheduledFrom = now)

  suspend fun putAway(dueAt: LocalDateTime, now: Instant, zone: TimeZone, comingBackAs: ActiveReminder? = null) {
    stateStore.writeAll(reconciler.putAway(dueAt, stateStore.readAll()) + listOfNotNull(comingBackAs))
    val passedAlarm = passedAlarm(now)
    if (passedAlarm == null) {
      saveAndSchedule(processTracked(now, zone, Repost.IfDosesChanged), now, zone)
    } else {
      showDueSince(passedAlarm, now, zone)
    }
  }

  suspend fun showDueSince(scheduledFireAt: Instant?, now: Instant, zone: TimeZone) {
    val updated = processTracked(now, zone, Repost.IfDosesChanged)
    val newlyFired = reconciler.fireNewlyDue(
      trackedDueAts = updated.map { it.dueAt }.toSet(),
      scheduledFireAt = scheduledFireAt,
      now = now,
      zone = zone,
    )
    saveAndSchedule(updated + newlyFired, now, zone)
  }

  private suspend fun processTracked(now: Instant, zone: TimeZone, repostShowing: Repost): List<ActiveReminder> =
    reconciler.processDue(stateStore.readAll(), now, zone, repostShowing)

  private suspend fun saveAndSchedule(
    tracked: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    nextScheduledFrom: Instant = truncateToMinute(now) + 1.minutes,
  ) {
    val missed = remindedUntil()?.let { reconciler.missedToFireNow(tracked, remindedUntil = it, now, zone) }.orEmpty()
    val activeReminders = tracked + reconciler.processDue(missed, now, zone, Repost.IfDosesChanged)
    stateStore.writeAll(activeReminders)
    val activeDueAts = activeReminders.mapTo(mutableSetOf()) { it.dueAt }
    val nextScheduled = doses.value.upcomingGroups(from = nextScheduledFrom, zone = zone)
      .firstOrNull { it.dueAt !in activeDueAts }
    val nextAlarm = (activeReminders.flatMap { triggerTimes(it, now, zone) } + listOfNotNull(nextScheduled?.fireAt))
      .minOrNull()
    stateStore.writeNextAlarm(nextAlarm?.let { ZonedInstant(it, zone) })
    if (nextAlarm != null) {
      alarmGateway.schedule(triggerAtMillis = nextAlarm.toEpochMilliseconds())
    } else {
      alarmGateway.cancel()
    }
    reset.onRemindersSet(now)
    listKeeper.update(activeReminders, nextAlarm, notShownFrom = nextScheduledFrom, now, zone)
  }

  private fun passedAlarm(now: Instant): Instant? = remindedUntil()?.at?.takeIf { it <= now }

  private fun remindedUntil(): ZonedInstant? =
    stateStore.readNextAlarm()?.let { it.copy(at = maxOf(it.at, stateStore.readMark().remindersFrom)) }

  private suspend fun triggerTimes(active: ActiveReminder, now: Instant, zone: TimeZone): List<Instant> {
    val missedAt = if (active.phase.isVisible) {
      doses.value.reminderDosesDue(active.dueAt, now, zone).earliestMissedAt()
    } else {
      null
    }
    return listOfNotNull(active.phase.nextTriggerAt, missedAt)
  }
}
