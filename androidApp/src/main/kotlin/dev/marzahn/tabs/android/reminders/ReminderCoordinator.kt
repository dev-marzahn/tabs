package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.cappedByMissedAt
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.isStillDueAt
import dev.marzahn.tabs.logic.reminders.reconcileWith
import dev.marzahn.tabs.logic.reminders.stillDueAt
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ReminderCoordinator(
  private val doses: Lazy<Doses>,
  private val intakeRepository: Lazy<IntakeRepository>,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val stateStore: ReminderStateStore,
  private val alarmGateway: ReminderAlarmGateway,
  private val notifier: ReminderNotifier,
) : ReminderScheduler {
  private val mutex = Mutex()

  override val exactAlarmsAllowed: Boolean
    get() = alarmGateway.exactAlarmsAllowed

  override suspend fun reschedule() {
    mutex.withLock {
      rescheduleLocked()
    }
  }

  suspend fun onAlarmFired(scheduledFireAt: Instant?) {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val activeReminders = processDueActiveReminders(now, zone)
      fireNewlyDueReminders(scheduledFireAt, now, zone, doses.value, notifier, activeReminders)
      stateStore.writeAll(activeReminders)
      scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway)
    }
  }

  suspend fun onTakeAll(dueAt: LocalDateTime) {
    answerAll(dueAt) { dose, answeredAt ->
      Intake.Taken.recordedNow(
        clock = clock,
        medicationId = dose.medication.id,
        dose = dose.ref,
        takenAt = answeredAt,
        amount = dose.amount,
      )
    }
  }

  suspend fun onSkipAll(dueAt: LocalDateTime) {
    answerAll(dueAt) { dose, answeredAt ->
      Intake.Skipped(
        medicationId = dose.medication.id,
        dose = dose.ref,
        skippedAt = answeredAt,
      )
    }
  }

  suspend fun onSnooze(dueAt: LocalDateTime) {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      notifier.cancel(dueAt)
      val remaining = stateStore.readAll().filterNot { it.dueAt == dueAt }.toMutableList()
      val snoozeUntil = truncateToMinute(now) + SNOOZE_INTERVAL
      val stillDueAtWake = doses.value.stillDueAt(dueAt, snoozeUntil, zone)
      if (stillDueAtWake.isNotEmpty()) {
        remaining.add(
          ActiveReminder(
            dueAt = dueAt,
            phase = ReminderPhase.Snoozed(wakeAt = snoozeUntil),
            isSnoozed = true,
          ),
        )
      }
      stateStore.writeAll(remaining)
      scheduleNextAlarm(remaining, now, zone, doses.value, alarmGateway)
    }
  }

  suspend fun onDismissed(dueAt: LocalDateTime) {
    mutex.withLock {
      notifier.cancel(dueAt)
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val remaining = stateStore.readAll().filterNot { it.dueAt == dueAt }
      stateStore.writeAll(remaining)
      scheduleNextAlarm(remaining, now, zone, doses.value, alarmGateway)
    }
  }

  suspend fun onBootCompleted() {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val today = now.toLocalDateTime(zone).date
      val reconciled = reconcileActiveReminders(now, zone)
      reconciled
        .filter { it.reminder.phase.isVisible }
        .forEach { it.repost(notifier) }
      val activeReminders = reconciled.mapTo(mutableListOf()) { it.reminder }
      val trackedDueAts = activeReminders.map { it.dueAt }.toSet()
      val missedToday = doses.value.forDate(today, zone)
        .filter { it.isStillDueAt(now) && it.dose.fireAt < now }
        .groupBy { it.dose.fireAt.toLocalDateTime(zone) }
        .filterKeys { it !in trackedDueAts }
        .toSortedMap()

      missedToday.forEach { (dueAt, statuses) ->
        val stillDue = statuses.map { it.dose }
        notifier.showGroup(
          dueAt = dueAt,
          doses = stillDue,
          snoozed = false,
          alert = true,
        )
        activeReminders.add(
          ActiveReminder(
            dueAt = dueAt,
            phase = ReminderPhase.Silent,
            shownDoseCount = stillDue.size,
          ),
        )
      }

      stateStore.writeAll(activeReminders)
      scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway, nextScheduledFrom = now)
    }
  }

  private suspend fun rescheduleLocked() {
    val now = clock.now()
    val zone = timeZoneProvider.current()
    val reconciled = reconcileActiveReminders(now, zone)
    reconciled
      .filter { it.reminder.phase.isVisible }
      .forEach { it.repost(notifier) }
    val activeReminders = reconciled.map { it.reminder }
    stateStore.writeAll(activeReminders)
    scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway, nextScheduledFrom = now)
  }

  private suspend fun answerAll(
    dueAt: LocalDateTime,
    toIntake: (Dose, Instant) -> Intake,
  ) {
    val intakes = mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val stillDue = doses.value.stillDueAt(dueAt, now, zone)
      if (stillDue.isEmpty()) {
        rescheduleLocked()
        emptyList()
      } else {
        val answeredAt = truncateToMinute(now)
        stillDue.map { dose -> toIntake(dose, answeredAt) }
      }
    }
    if (intakes.isNotEmpty()) {
      intakeRepository.value.recordAll(intakes)
    }
  }

  private suspend fun reconcileActiveReminders(
    now: Instant,
    zone: TimeZone,
  ): List<ReconciledReminder> = buildList {
    for (active in stateStore.readAll()) {
      val stillDue = doses.value.stillDueAt(active.dueAt, now, zone)
      if (stillDue.isEmpty()) {
        notifier.cancel(active.dueAt)
      } else {
        reconcileKeptReminder(active, stillDue)?.let(::add)
      }
    }
  }

  private suspend fun processDueActiveReminders(
    now: Instant,
    zone: TimeZone,
  ): MutableList<ActiveReminder> {
    val updated = mutableListOf<ActiveReminder>()
    val nextRepeatAt = truncateToMinute(now) + REPEAT_INTERVAL
    for (active in stateStore.readAll()) {
      val stillDue = doses.value.stillDueAt(active.dueAt, now, zone)
      if (stillDue.isEmpty()) {
        notifier.cancel(active.dueAt)
        continue
      }
      val nextTrigger = active.phase.nextTriggerAt
      if (nextTrigger == null || nextTrigger > now) {
        val kept = reconcileKeptReminder(active, stillDue)
        if (kept != null) {
          if (kept.dosesChanged) {
            kept.repost(notifier)
          }
          updated.add(kept.reminder)
        }
      } else {
        notifier.showGroup(
          dueAt = active.dueAt,
          doses = stillDue,
          snoozed = active.isSnoozed,
          alert = true,
        )
        val nextPhase = active.phase
          .advanceAfterFire(nextRepeatAt, MAX_REPEATS)
          .cappedByMissedAt(stillDue)
        updated.add(
          active.copy(
            phase = nextPhase,
            shownDoseCount = stillDue.size,
          ),
        )
      }
    }
    return updated
  }

  companion object {
    const val MAX_REPEATS = 3
    val REPEAT_INTERVAL = 10.minutes
    val SNOOZE_INTERVAL = 15.minutes
  }
}

private const val MILLIS_PER_MINUTE = 60_000L

private suspend fun scheduleNextAlarm(
  activeReminders: List<ActiveReminder>,
  now: Instant,
  zone: TimeZone,
  doses: Doses,
  alarmGateway: ReminderAlarmGateway,
  nextScheduledFrom: Instant = truncateToMinute(now) + 1.minutes,
) {
  val activeDueAts = activeReminders.mapTo(mutableSetOf()) { it.dueAt }
  val nextScheduled = doses.upcomingGroups(from = nextScheduledFrom, zone = zone)
    .firstOrNull { it.dueAt !in activeDueAts }
  val triggerTimes = buildList {
    if (nextScheduled != null) add(nextScheduled.fireAt)
    activeReminders.forEach { active ->
      active.phase.nextTriggerAt?.let(::add)
      if (active.phase.isVisible) {
        doses.stillDueAt(active.dueAt, now, zone)
          .earliestMissedAt()
          ?.let(::add)
      }
    }
  }
  val earliest = triggerTimes.minOrNull()
  if (earliest != null) {
    alarmGateway.schedule(triggerAtMillis = earliest.toEpochMilliseconds())
  } else {
    alarmGateway.cancel()
  }
}

private data class ReconciledReminder(
  val reminder: ActiveReminder,
  val stillDue: List<Dose>,
  val dosesChanged: Boolean,
) {
  fun repost(notifier: ReminderNotifier) {
    notifier.showGroup(
      dueAt = reminder.dueAt,
      doses = stillDue,
      snoozed = reminder.isSnoozed,
      alert = false,
    )
  }
}

private fun reconcileKeptReminder(
  active: ActiveReminder,
  stillDue: List<Dose>,
): ReconciledReminder? {
  val reconciledPhase = active.phase.reconcileWith(stillDue) ?: return null
  return if (!reconciledPhase.isVisible) {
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
}

private suspend fun fireNewlyDueReminders(
  scheduledFireAt: Instant?,
  now: Instant,
  zone: TimeZone,
  doses: Doses,
  notifier: ReminderNotifier,
  activeReminders: MutableList<ActiveReminder>,
) {
  val trackedDueAts = activeReminders.map { it.dueAt }.toMutableSet()
  val minuteNow = truncateToMinute(now)
  val start = if (scheduledFireAt != null && scheduledFireAt < minuteNow) {
    scheduledFireAt
  } else {
    minuteNow
  }
  doses.upcomingGroups(from = start, zone = zone)
    .takeWhile { it.fireAt <= now }
    .collect { group ->
      val stillDue = group.doses.filter { it.isStillDueAt(now) }
      if (stillDue.isNotEmpty() && trackedDueAts.add(group.dueAt)) {
        notifier.show(group.copy(doses = stillDue), snoozed = false, alert = true)
        val initialPhase = ReminderPhase.Repeating(
          repeatsSent = 0,
          nextRepeatAt = minuteNow + ReminderCoordinator.REPEAT_INTERVAL,
        ).cappedByMissedAt(stillDue)
        activeReminders.add(
          ActiveReminder(
            dueAt = group.dueAt,
            phase = initialPhase,
            shownDoseCount = stillDue.size,
          ),
        )
      }
    }
}

private fun Doses.upcomingGroups(from: Instant, zone: TimeZone): Flow<ReminderGroup> = flow {
  var cursor = from
  while (true) {
    val group = nextReminder(from = cursor, timeZone = zone) ?: break
    emit(group)
    cursor = group.fireAt + 1.minutes
  }
}

private fun ReminderNotifier.showGroup(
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

private fun truncateToMinute(instant: Instant): Instant {
  val truncatedMillis = Math.floorDiv(instant.toEpochMilliseconds(), MILLIS_PER_MINUTE) *
    MILLIS_PER_MINUTE
  return Instant.fromEpochMilliseconds(truncatedMillis)
}
