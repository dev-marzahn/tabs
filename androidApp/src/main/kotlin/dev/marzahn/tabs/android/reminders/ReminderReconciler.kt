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
  suspend fun restore(
    reminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
  ): List<ActiveReminder> = reconcileEach(reminders, now, zone) { active, stillDue ->
    reconcileKept(active, stillDue) { it.reminder.phase.isVisible }
  }

  suspend fun refreshShown(reminders: List<ActiveReminder>, now: Instant, zone: TimeZone) {
    val showing = reminders.filter { it.phase.isVisible && notifier.isShowing(it.dueAt) }
    reconcileEach(showing, now, zone) { active, stillDue ->
      notifier.showGroup(active.dueAt, stillDue, active.isSnoozed, alert = false)
      active
    }
  }

  suspend fun processDue(
    reminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    nextRepeatAt: Instant,
  ): List<ActiveReminder> = reconcileEach(reminders, now, zone) { active, stillDue ->
    val nextTrigger = active.phase.nextTriggerAt
    if (nextTrigger == null || nextTrigger > now) {
      reconcileKept(active, stillDue) { it.dosesChanged }
    } else {
      notifier.showGroup(
        dueAt = active.dueAt,
        doses = stillDue,
        snoozed = active.isSnoozed,
        alert = true,
      )
      val nextPhase = active.phase
        .advanceAfterFire(nextRepeatAt, ReminderCoordinator.MAX_REPEATS)
        .cappedByMissedAt(stillDue)
      active.copy(
        phase = nextPhase,
        shownDoseCount = stillDue.size,
      )
    }
  }

  suspend fun overdueToday(
    tracked: List<ActiveReminder>,
    since: Instant,
    now: Instant,
    zone: TimeZone,
  ): List<ActiveReminder> = doses.value.forDate(now.toLocalDateTime(zone).date, zone)
    .filter { it.isStillDueAt(now) && it.dose.fireAt >= since && it.dose.fireAt < now }
    .map { it.dose.fireAt.toLocalDateTime(zone) }
    .distinct()
    .filter { dueAt -> tracked.none { it.dueAt == dueAt } }
    .sorted()
    .map { dueAt ->
      val lastRepeat = ReminderPhase.Repeating(
        repeatsSent = ReminderCoordinator.MAX_REPEATS - 1,
        nextRepeatAt = now,
      )
      ActiveReminder(dueAt = dueAt, phase = lastRepeat)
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
            nextRepeatAt = minuteNow + ReminderCoordinator.REPEAT_INTERVAL,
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

  private fun reconcileKept(
    active: ActiveReminder,
    stillDue: List<Dose>,
    shouldRepost: (ReconciledReminder) -> Boolean,
  ): ActiveReminder? {
    val reconciledPhase = active.phase.reconcileWith(stillDue) ?: return null
    val kept = if (!reconciledPhase.isVisible) {
      ReconciledReminder(reminder = active, stillDue = stillDue, dosesChanged = false)
    } else {
      ReconciledReminder(
        reminder = active.copy(
          phase = reconciledPhase,
          shownDoseCount = stillDue.size,
        ),
        stillDue = stillDue,
        dosesChanged = active.shownDoseCount != stillDue.size,
      )
    }
    if (shouldRepost(kept)) {
      notifier.showGroup(
        dueAt = kept.reminder.dueAt,
        doses = kept.stillDue,
        snoozed = kept.reminder.isSnoozed,
        alert = false,
      )
    }
    return kept.reminder
  }
}

private data class ReconciledReminder(
  val reminder: ActiveReminder,
  val stillDue: List<Dose>,
  val dosesChanged: Boolean,
)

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
