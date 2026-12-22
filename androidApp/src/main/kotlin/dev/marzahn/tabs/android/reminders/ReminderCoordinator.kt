package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.reminders.earliestMissedAt
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class ReminderAction { TakeAll, SkipAll, Snooze, Dismiss }

class ReminderCoordinator(
  private val doses: Lazy<Doses>,
  private val intakeRepository: Lazy<IntakeRepository>,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val stateStore: ReminderStateStore,
  private val alarmGateway: ReminderAlarmGateway,
  private val notifier: ReminderNotifier,
) : ReminderScheduler, ReminderReset {
  private val mutex = Mutex()
  private val answering = Mutex()
  private val reconciler = ReminderReconciler(doses, notifier)
  private val reset = RestoreReset(stateStore, notifier, reconciler)

  val shownReminders = ShownReminders {
    handle { now, zone ->
      val hasUnfinishedReset = stateStore.readMark().resetStep != null
      if (hasUnfinishedReset) rescheduleLocked(now, zone) else reconciler.refreshShown(stateStore.readAll(), now, zone)
    }
  }

  override val exactAlarmsAllowed: Boolean
    get() = alarmGateway.exactAlarmsAllowed

  override val restoreWithUnsetReminders: StateFlow<Int?>
    get() = reset.restoreWithUnsetReminders

  override suspend fun resetAfter(replaceData: suspend (restoreId: Int) -> Unit): Boolean =
    answering.withLock {
      mutex.withLock { reset.replaceUnderNewMark(replaceData) }
      tryReschedule()
    }

  override suspend fun reschedule() = handle(::rescheduleLocked)

  suspend fun onAlarmFired(scheduledFireAt: Instant?) {
    handle { now, zone ->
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

  suspend fun onAction(reminder: ShownReminder, action: ReminderAction) = when (action) {
    ReminderAction.TakeAll -> answerAll(reminder, Dose::takenAt)
    ReminderAction.SkipAll -> answerAll(reminder, Dose::skippedAt)
    ReminderAction.Snooze -> putAway(reminder) { now, zone -> doses.value.snoozedReminder(reminder.dueAt, now, zone) }
    ReminderAction.Dismiss -> putAway(reminder) { _, _ -> null }
  }

  suspend fun onBootCompleted() {
    handle { now, zone ->
      val restored = reconciler.restore(stateStore.readAll(), now, zone)
      val overdue = reconciler.overdueToday(restored, since = Instant.DISTANT_PAST, now, zone)
      val caughtUp = reconciler.processDue(overdue, now, zone, nextRepeatAt = now)
      saveAndSchedule(restored + caughtUp, now, zone, nextScheduledFrom = now)
    }
  }

  private suspend fun handle(work: suspend (now: Instant, zone: TimeZone) -> Unit) {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      reset.reportingUnsetReminders {
        reset.catchUp(now, zone)
        work(now, zone)
      }
    }
  }

  private suspend fun handleTapOn(
    reminder: ShownReminder,
    work: suspend (now: Instant, zone: TimeZone) -> Unit,
  ) = handle { now, zone ->
    if (reminder.restoreId == stateStore.readMark().restoreId) work(now, zone) else rescheduleLocked(now, zone)
  }

  private suspend fun rescheduleLocked(now: Instant, zone: TimeZone) {
    val activeReminders = reconciler.restore(stateStore.readAll(), now, zone)
    saveAndSchedule(activeReminders, now, zone, nextScheduledFrom = now)
  }

  private suspend fun answerAll(
    reminder: ShownReminder,
    toIntake: (Dose, Instant) -> Intake,
  ) {
    answering.withLock {
      var intakes = emptyList<Intake>()
      handleTapOn(reminder) { now, zone ->
        intakes = doses.value.reminderDosesDue(reminder.dueAt, now, zone).map { dose -> toIntake(dose, now) }
        if (intakes.isEmpty()) rescheduleLocked(now, zone)
      }
      intakeRepository.value.recordAll(intakes)
    }
  }

  private suspend fun putAway(
    reminder: ShownReminder,
    comingBackAs: suspend (now: Instant, zone: TimeZone) -> ActiveReminder?,
  ) = handleTapOn(reminder) { now, zone ->
    notifier.cancel(reminder.dueAt)
    val others = stateStore.readAll().filterNot { it.dueAt == reminder.dueAt }
    saveAndSchedule(others + listOfNotNull(comingBackAs(now, zone)), now, zone)
  }

  private suspend fun saveAndSchedule(
    activeReminders: List<ActiveReminder>,
    now: Instant,
    zone: TimeZone,
    nextScheduledFrom: Instant = truncateToMinute(now) + 1.minutes,
  ) {
    stateStore.writeAll(activeReminders)
    scheduleNextAlarm(activeReminders, now, zone, doses.value, alarmGateway, nextScheduledFrom)
    reset.onRemindersSet()
  }

  companion object {
    const val MAX_REPEATS = 3
    val REPEAT_INTERVAL = 10.minutes
    val SNOOZE_INTERVAL = 15.minutes
  }
}

private const val MILLIS_PER_MINUTE = 60_000L

private fun Dose.takenAt(answeredAt: Instant): Intake =
  Intake.Taken(
    medicationId = medication.id,
    dose = ref,
    takenAt = truncateToMinute(answeredAt),
    amount = amount,
    recordedAt = answeredAt,
  )

private fun Dose.skippedAt(answeredAt: Instant): Intake =
  Intake.Skipped(
    medicationId = medication.id,
    dose = ref,
    skippedAt = truncateToMinute(answeredAt),
  )

private suspend fun Doses.snoozedReminder(dueAt: LocalDateTime, now: Instant, zone: TimeZone): ActiveReminder? {
  val wakeAt = truncateToMinute(now) + ReminderCoordinator.SNOOZE_INTERVAL
  return ActiveReminder(dueAt = dueAt, phase = ReminderPhase.Snoozed(wakeAt), isSnoozed = true)
    .takeIf { reminderDosesDue(dueAt, now, zone).hasAnyStillDueAt(wakeAt) }
}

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
