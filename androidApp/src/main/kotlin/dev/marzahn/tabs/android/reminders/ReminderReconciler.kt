package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.cappedByMissedAt
import dev.marzahn.tabs.logic.reminders.reconcileWith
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
    reconcileEach(showing, now, zone) { active, stillDue ->
      keep(active, active.phase, stillDue, Repost.Always)
    }
  }

  suspend fun processDue(
    reminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    repostShowing: Repost,
  ): List<ActiveReminder> = reconcileEach(reminders, now, zone) { active, stillDue ->
    val nextTrigger = active.phase.nextTriggerAt
    if (nextTrigger == null || nextTrigger > now) {
      active.phase.reconcileWith(stillDue)?.let { phase -> keep(active, phase, stillDue, repostShowing) }
    } else {
      notifier.showGroup(
        dueAt = active.dueAt,
        doses = stillDue,
        snoozed = active.isSnoozed,
        alert = true,
      )
      val nextPhase = active.phase
        .advanceAfterFire(nextRepeatAfter(now), ReminderCoordinator.MAX_REPEATS)
        .cappedByMissedAt(stillDue)
      active.copy(
        phase = nextPhase,
        shownDoseCount = stillDue.size,
      )
    }
  }

  suspend fun missedToFireOnce(
    tracked: List<ActiveReminder>,
    remindedUntil: ZonedInstant,
    now: Instant,
    zone: TimeZone,
  ): List<ActiveReminder> = missedToday(remindedUntil, now, zone)
    .map { it.fireAt.toLocalDateTime(zone) }
    .distinct()
    .filter { dueAt -> tracked.none { it.dueAt == dueAt } }
    .sorted()
    .map { dueAt -> ActiveReminder(dueAt = dueAt, phase = lastRepeatAt(now)) }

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
          val initialPhase = ReminderPhase.Repeating(
            repeatsSent = 0,
            nextRepeatAt = nextRepeatAfter(now),
          ).cappedByMissedAt(stillDue)
          fired.add(
            ActiveReminder(
              dueAt = group.dueAt,
              phase = initialPhase,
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

  private fun keep(
    active: ActiveReminder,
    phase: ReminderPhase,
    stillDue: List<Dose>,
    repostShowing: Repost,
  ): ActiveReminder {
    if (!phase.isVisible) return active
    if (repostShowing == Repost.Always || active.shownDoseCount != stillDue.size) {
      notifier.showGroup(active.dueAt, stillDue, active.isSnoozed, alert = false)
    }
    return active.copy(phase = phase, shownDoseCount = stillDue.size)
  }
}

internal enum class Repost { Always, IfDosesChanged }

private fun nextRepeatAfter(now: Instant): Instant = truncateToMinute(now) + ReminderCoordinator.REPEAT_INTERVAL

private fun lastRepeatAt(time: Instant): ReminderPhase =
  ReminderPhase.Repeating(repeatsSent = ReminderCoordinator.MAX_REPEATS - 1, nextRepeatAt = time)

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
