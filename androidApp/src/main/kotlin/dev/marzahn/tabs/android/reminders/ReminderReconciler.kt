package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import kotlinx.coroutines.flow.takeWhile
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal class ReminderReconciler(
  private val doses: Lazy<Doses>,
  private val notifier: ReminderNotifier,
) {
  suspend fun refreshShown(reminders: List<ActiveReminder>, now: Instant, zone: TimeZone) {
    val showing = reminders.filter { it.phase.isVisible && notifier.isShowing(it.dueAt) }
    reconcileEach(showing, now, zone) { active, stillDue -> post(active, stillDue, alert = false) }
  }

  fun putAway(dueAt: LocalDateTime, reminders: List<ActiveReminder>): List<ActiveReminder> {
    notifier.cancel(dueAt)
    return reminders.filterNot { it.dueAt == dueAt }
  }

  suspend fun processDue(
    reminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    repostShowing: Repost,
  ): List<ActiveReminder> = reconcileEach(reminders.map { it.withinItsInterval(now) }, now, zone) { active, stillDue ->
    when {
      active.phase.nextTriggerAt <= now ->
        post(active, stillDue, alert = true).copy(phase = ReminderPhase.Repeating(nextRepeatAfter(now)))
      !active.phase.isVisible -> active.takeIf { stillDue.hasAnyStillDueAt(active.phase.nextTriggerAt) }
      repostShowing == Repost.Always || active.shownDoseCount != stillDue.size ->
        post(active, stillDue, alert = false)
      else -> active
    }
  }

  suspend fun missedToFireNow(
    tracked: List<ActiveReminder>,
    remindedUntil: ZonedInstant,
    now: Instant,
    zone: TimeZone,
  ): List<ActiveReminder> = missedToday(remindedUntil, now, zone)
    .map { it.fireAt.toLocalDateTime(zone) }
    .distinct()
    .filter { dueAt -> tracked.none { it.dueAt == dueAt } }
    .sorted()
    .map { dueAt -> ActiveReminder(dueAt, ReminderPhase.Repeating(nextRepeatAt = now)) }

  private suspend fun missedToday(remindedUntil: ZonedInstant, now: Instant, zone: TimeZone): List<Dose> {
    val today = now.toLocalDateTime(zone).date
    val alreadyReminded = doses.value.forDate(today, remindedUntil.zone)
      .filter { it.dose.fireAt < remindedUntil.at }
      .mapTo(mutableSetOf()) { it.dose.ref }
    return doses.value.forDate(today, zone)
      .filter { it.isStillDueAt(now) && it.dose.fireAt < now }
      .map { it.dose }
      .filter { it.ref !in alreadyReminded }
  }

  suspend fun fireNewlyDue(
    trackedDueAts: Set<LocalDateTime>,
    scheduledFireAt: Instant?,
    now: Instant,
    zone: TimeZone,
  ): List<ActiveReminder> {
    val seen = trackedDueAts.toMutableSet()
    val minuteNow = truncateToMinute(now)
    val start = if (scheduledFireAt != null && scheduledFireAt < minuteNow) {
      scheduledFireAt
    } else {
      minuteNow
    }
    val fired = mutableListOf<ActiveReminder>()
    doses.value.upcomingGroups(from = start, zone = zone)
      .takeWhile { it.fireAt <= now }
      .collect { group ->
        val stillDue = group.doses.filter { it.isStillDueAt(now) }
        if (stillDue.isNotEmpty() && seen.add(group.dueAt)) {
          notifier.show(group.copy(doses = stillDue), snoozed = false, alert = true)
          fired.add(
            ActiveReminder(
              dueAt = group.dueAt,
              phase = ReminderPhase.Repeating(nextRepeatAt = nextRepeatAfter(now)),
              shownDoseCount = stillDue.size,
            ),
          )
        }
      }
    return fired
  }

  private suspend fun reconcileEach(
    reminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    handle: (ActiveReminder, List<Dose>) -> ActiveReminder?,
  ): List<ActiveReminder> = reminders.mapNotNull { active ->
    val stillDue = doses.value.reminderDosesDue(active.dueAt, now, zone)
    if (stillDue.isEmpty()) {
      notifier.cancel(active.dueAt)
      null
    } else {
      handle(active, stillDue)
    }
  }

  private fun post(active: ActiveReminder, stillDue: List<Dose>, alert: Boolean): ActiveReminder {
    notifier.showGroup(active.dueAt, stillDue, active.isSnoozed, alert)
    return active.copy(shownDoseCount = stillDue.size)
  }
}

internal enum class Repost { Always, IfDosesChanged }

private fun ActiveReminder.withinItsInterval(now: Instant): ActiveReminder = copy(
  phase = when (phase) {
    is ReminderPhase.Repeating -> phase.copy(nextRepeatAt = minOf(phase.nextRepeatAt, nextRepeatAfter(now)))
    is ReminderPhase.Snoozed -> phase.copy(wakeAt = minOf(phase.wakeAt, snoozeEndAfter(now)))
  },
)

internal fun nextRepeatAfter(now: Instant): Instant = truncateToMinute(now) + ReminderCoordinator.REPEAT_INTERVAL

internal fun snoozeEndAfter(now: Instant): Instant = truncateToMinute(now) + ReminderCoordinator.SNOOZE_INTERVAL

internal fun ReminderNotifier.showGroup(
  dueAt: LocalDateTime,
  doses: List<Dose>,
  snoozed: Boolean,
  alert: Boolean,
) {
  show(
    group = ReminderGroup(
      dueAt = dueAt,
      fireAt = doses.first().fireAt,
      doses = doses,
    ),
    snoozed = snoozed,
    alert = alert,
  )
}
