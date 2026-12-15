package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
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
      Intake.Taken(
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
      if (doses.value.unansweredAt(dueAt, zone).isNotEmpty()) {
        val snoozeUntil = truncateToMinute(now) + SNOOZE_INTERVAL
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
      val activeReminders = reconcileActiveReminders(zone)
      val trackedDueAts = activeReminders.map { it.dueAt }.toSet()
      val missedToday = doses.value.forDate(today, zone)
        .filter { it.intake == null && it.dose.fireAt < now }
        .groupBy { it.dose.fireAt.toLocalDateTime(zone) }
        .filterKeys { it !in trackedDueAts }
        .toSortedMap()

      missedToday.forEach { (dueAt, statuses) ->
        notifier.showGroup(
          dueAt = dueAt,
          doses = statuses.map { it.dose },
          snoozed = false,
          alert = true,
        )
        activeReminders.add(ActiveReminder(dueAt = dueAt, phase = ReminderPhase.Silent))
      }

      stateStore.writeAll(activeReminders)
      scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway)
    }
  }

  private suspend fun rescheduleLocked() {
    val now = clock.now()
    val zone = timeZoneProvider.current()
    val reconciled = reconcileActiveReminders(zone)
    stateStore.writeAll(reconciled)
    scheduleNextAlarm(reconciled, now, zone, doses.value, alarmGateway)
  }

  private suspend fun answerAll(
    dueAt: LocalDateTime,
    toIntake: (Dose, Instant) -> Intake,
  ) {
    val intakes = mutex.withLock {
      val zone = timeZoneProvider.current()
      val unanswered = doses.value.unansweredAt(dueAt, zone)
      if (unanswered.isEmpty()) {
        rescheduleLocked()
        emptyList()
      } else {
        val answeredAt = truncateToMinute(clock.now())
        unanswered.map { dose -> toIntake(dose, answeredAt) }
      }
    }
    if (intakes.isNotEmpty()) {
      intakeRepository.value.recordAll(intakes)
    }
  }

  private suspend fun reconcileActiveReminders(zone: TimeZone): MutableList<ActiveReminder> {
    val reconciled = mutableListOf<ActiveReminder>()
    for (active in stateStore.readAll()) {
      val unanswered = doses.value.unansweredAt(active.dueAt, zone)
      if (unanswered.isEmpty()) {
        notifier.cancel(active.dueAt)
      } else {
        if (active.phase.isVisible) {
          notifier.showGroup(
            dueAt = active.dueAt,
            doses = unanswered,
            snoozed = active.isSnoozed,
            alert = false,
          )
        }
        reconciled.add(active)
      }
    }
    return reconciled
  }

  private suspend fun processDueActiveReminders(
    now: Instant,
    zone: TimeZone,
  ): MutableList<ActiveReminder> {
    val updated = mutableListOf<ActiveReminder>()
    val nextRepeatAt = truncateToMinute(now) + REPEAT_INTERVAL
    for (active in stateStore.readAll()) {
      val nextTrigger = active.phase.nextTriggerAt
      if (nextTrigger == null || nextTrigger > now) {
        updated.add(active)
      } else {
        val unanswered = doses.value.unansweredAt(active.dueAt, zone)
        if (unanswered.isEmpty()) {
          notifier.cancel(active.dueAt)
        } else {
          notifier.showGroup(
            dueAt = active.dueAt,
            doses = unanswered,
            snoozed = active.isSnoozed,
            alert = true,
          )
          updated.add(active.copy(phase = active.phase.advanceAfterFire(nextRepeatAt, MAX_REPEATS)))
        }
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
      if (trackedDueAts.add(group.dueAt)) {
        notifier.show(group, snoozed = false, alert = true)
        activeReminders.add(
          ActiveReminder(
            dueAt = group.dueAt,
            phase = ReminderPhase.Repeating(
              repeatsSent = 0,
              nextRepeatAt = minuteNow + ReminderCoordinator.REPEAT_INTERVAL,
            ),
          ),
        )
      }
    }
}

private suspend fun scheduleNextAlarm(
  activeReminders: List<ActiveReminder>,
  now: Instant,
  zone: TimeZone,
  doses: Doses,
  alarmGateway: ReminderAlarmGateway,
) {
  val activeDueAts = activeReminders.mapTo(mutableSetOf()) { it.dueAt }
  val nextScheduled = doses.upcomingGroups(from = now, zone = zone)
    .firstOrNull { it.dueAt !in activeDueAts }
  val triggerTimes = buildList {
    if (nextScheduled != null) add(nextScheduled.fireAt)
    activeReminders.mapNotNullTo(this) { it.phase.nextTriggerAt }
  }
  val earliest = triggerTimes.minOrNull()
  if (earliest != null) {
    alarmGateway.schedule(triggerAtMillis = earliest.toEpochMilliseconds())
  } else {
    alarmGateway.cancel()
  }
}

private suspend fun Doses.unansweredAt(
  dueAt: LocalDateTime,
  zone: TimeZone,
): List<Dose> =
  forDate(dueAt.date, zone)
    .filter { it.intake == null && it.dose.fireAt.toLocalDateTime(zone) == dueAt }
    .map { it.dose }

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
