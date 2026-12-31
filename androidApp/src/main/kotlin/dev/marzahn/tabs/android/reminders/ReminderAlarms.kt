package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.truncateToMinute
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import dev.marzahn.tabs.logic.reminders.snoozeEndAfter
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
  suspend fun reschedule(now: Instant, zone: TimeZone) =
    saveAndSchedule(Repost.Always, nextScheduledFrom = now, now, zone)

  suspend fun rescheduleUnlessAlarmPassed(now: Instant, zone: TimeZone) {
    val remindedUntil = remindedUntil()
    val alarmPassed = remindedUntil != null && remindedUntil.at <= now
    if (!alarmPassed) reschedule(now, zone)
  }

  suspend fun snooze(dueAt: LocalDateTime, now: Instant, zone: TimeZone): Instant? {
    val dosesDue = doses.value.reminderDosesDue(dueAt, now, zone)
    val backAt = snoozeEndAfter(now).takeIf(dosesDue::hasAnyStillDueAt)
    val snoozed = backAt?.let { ActiveReminder(dueAt, ReminderPhase.Snoozed(wakeAt = it), isSnoozed = true) }
    putAway(dueAt, now, zone, comingBackAs = snoozed)
    return backAt
  }

  suspend fun putAway(dueAt: LocalDateTime, now: Instant, zone: TimeZone, comingBackAs: ActiveReminder? = null) {
    stateStore.writeAll(reconciler.putAway(dueAt, stateStore.readAll()) + listOfNotNull(comingBackAs))
    showDue(now, zone)
  }

  suspend fun showDue(now: Instant, zone: TimeZone) =
    saveAndSchedule(Repost.IfDosesChanged, nextScheduledFrom = truncateToMinute(now) + 1.minutes, now, zone)

  private suspend fun saveAndSchedule(
    repostShowing: Repost,
    nextScheduledFrom: Instant,
    now: Instant,
    zone: TimeZone,
  ) {
    val tracked = reconciler.processDue(stateStore.readAll(), now, zone, repostShowing)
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
