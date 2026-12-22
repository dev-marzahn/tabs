package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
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
  private val reconciler = ReminderReconciler(doses, notifier)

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
      val updated = reconciler.processDue(
        reminders = stateStore.readAll(),
        now = now,
        zone = zone,
        nextRepeatAt = truncateToMinute(now) + REPEAT_INTERVAL,
      )
      val newlyFired = reconciler.fireNewlyDue(
        trackedDueAts = updated.map { it.dueAt }.toSet(),
        scheduledFireAt = scheduledFireAt,
        now = now,
        zone = zone,
      )
      saveAndSchedule(updated + newlyFired, now, zone)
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
      if (doses.value.reminderDosesDue(dueAt, now, zone).hasAnyStillDueAt(snoozeUntil)) {
        remaining.add(
          ActiveReminder(
            dueAt = dueAt,
            phase = ReminderPhase.Snoozed(wakeAt = snoozeUntil),
            isSnoozed = true,
          ),
        )
      }
      saveAndSchedule(remaining, now, zone)
    }
  }

  suspend fun onDismissed(dueAt: LocalDateTime) {
    mutex.withLock {
      notifier.cancel(dueAt)
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val remaining = stateStore.readAll().filterNot { it.dueAt == dueAt }
      saveAndSchedule(remaining, now, zone)
    }
  }

  suspend fun onBootCompleted() {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val today = now.toLocalDateTime(zone).date
      val restored = reconciler.restore(stateStore.readAll(), now, zone)
      val trackedDueAts = restored.map { it.dueAt }.toSet()
      val missedToday = doses.value.forDate(today, zone)
        .filter { it.isStillDueAt(now) && it.dose.fireAt < now }
        .groupBy { it.dose.fireAt.toLocalDateTime(zone) }
        .filterKeys { it !in trackedDueAts }
        .toSortedMap()

      val caughtUp = missedToday.map { (dueAt, statuses) ->
        val stillDue = statuses.map { it.dose }
        notifier.showGroup(
          dueAt = dueAt,
          doses = stillDue,
          snoozed = false,
          alert = true,
        )
        ActiveReminder(
          dueAt = dueAt,
          phase = ReminderPhase.Silent,
          shownDoseCount = stillDue.size,
        )
      }

      saveAndSchedule(restored + caughtUp, now, zone, nextScheduledFrom = now)
    }
  }

  private suspend fun rescheduleLocked() {
    val now = clock.now()
    val zone = timeZoneProvider.current()
    val activeReminders = reconciler.restore(stateStore.readAll(), now, zone)
    saveAndSchedule(activeReminders, now, zone, nextScheduledFrom = now)
  }

  private suspend fun answerAll(
    dueAt: LocalDateTime,
    toIntake: (Dose, Instant) -> Intake,
  ) {
    val intakes = mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      val stillDue = doses.value.reminderDosesDue(dueAt, now, zone)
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

  private suspend fun saveAndSchedule(
    activeReminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    nextScheduledFrom: Instant = truncateToMinute(now) + 1.minutes,
  ) {
    stateStore.writeAll(activeReminders)
    scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway, nextScheduledFrom)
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
  nextScheduledFrom: Instant,
) {
  val activeDueAts = activeReminders.mapTo(mutableSetOf()) { it.dueAt }
  val nextScheduled = doses.upcomingGroups(from = nextScheduledFrom, zone = zone)
    .firstOrNull { it.dueAt !in activeDueAts }
  val triggerTimes = buildList {
    if (nextScheduled != null) add(nextScheduled.fireAt)
    activeReminders.forEach { active ->
      active.phase.nextTriggerAt?.let(::add)
      if (active.phase.isVisible) {
        doses.reminderDosesDue(active.dueAt, now, zone)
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

internal fun Doses.upcomingGroups(from: Instant, zone: TimeZone): Flow<ReminderGroup> = flow {
  var cursor = from
  while (true) {
    val group = nextReminder(from = cursor, timeZone = zone) ?: break
    emit(group)
    cursor = group.fireAt + 1.minutes
  }
}

internal fun truncateToMinute(instant: Instant): Instant {
  val truncatedMillis = Math.floorDiv(instant.toEpochMilliseconds(), MILLIS_PER_MINUTE) *
    MILLIS_PER_MINUTE
  return Instant.fromEpochMilliseconds(truncatedMillis)
}
