package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.reminderDosesDue
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
  notifier: ReminderNotifier,
  reminderList: ReminderList,
  changesBeforeUnlock: ChangesBeforeUnlock,
) : ReminderScheduler, ReminderReset, RemindersToAdjust<Unit> {
  private val mutex = Mutex()
  private val answering = Mutex()
  private val reconciler = ReminderReconciler(doses, notifier)
  private val reset = RestoreReset(stateStore, notifier, reconciler)
  private val listKeeper = ReminderListKeeper(doses, reminderList)
  private val unlockTakeover = UnlockTakeover(stateStore, changesBeforeUnlock)
  private val alarms = ReminderAlarms(doses, stateStore, alarmGateway, reconciler, reset, listKeeper)

  val shownReminders = ShownReminders {
    handle { now, zone ->
      val hasUnfinishedReset = stateStore.readMark().resetStep != null
      if (hasUnfinishedReset) alarms.reschedule(now, zone) else reconciler.refreshShown(stateStore.readAll(), now, zone)
    }
  }

  override val exactAlarmsAllowed: Boolean
    get() = alarmGateway.exactAlarmsAllowed

  override val lastRestoreId: Int get() = stateStore.readMark().restoreId

  override val restoreWithUnsetReminders: StateFlow<Int?>
    get() = reset.restoreWithUnsetReminders

  override suspend fun resetAfter(
    passedDoses: PassedDoses,
    replaceData: suspend (restoreId: Int) -> Unit,
  ): Boolean =
    answering.withLock {
      mutex.withLock { reset.replaceUnderNewMark(passedDoses, replaceData) }
      tryReschedule()
    }

  override suspend fun reschedule() = handle(alarms::reschedule)

  suspend fun onAlarmFired(scheduledFireAt: Instant?) =
    handle { now, zone -> alarms.showDueSince(scheduledFireAt, now, zone) }

  suspend fun onAlarmsHeldBack() = handle { now, zone ->
    alarms.reschedule(now, zone)
    stateStore.flush()
  }

  suspend fun onAction(reminder: ShownReminder, action: ReminderAction) = when (action) {
    ReminderAction.TakeAll -> answerAll(reminder, Dose::takenAt)
    ReminderAction.SkipAll -> answerAll(reminder, Dose::skippedAt)
    ReminderAction.Snooze -> handleTapOn(reminder) { now, zone ->
      val snoozed = doses.value.snoozedReminder(reminder.dueAt, now, zone)
      alarms.putAway(reminder.dueAt, now, zone, comingBackAs = snoozed)
    }
    ReminderAction.Dismiss -> handleTapOn(reminder) { now, zone -> alarms.putAway(reminder.dueAt, now, zone) }
  }

  suspend fun onDismissedWithoutRestoreId(dueAt: LocalDateTime) =
    handle { now, zone -> alarms.putAway(dueAt, now, zone) }

  override suspend fun rescheduleUnlessAlarmPassed() = handle(alarms::rescheduleUnlessAlarmPassed)

  override suspend fun catchUpAfterGap() = handle(alarms::catchUp)

  private suspend fun handle(work: suspend (now: Instant, zone: TimeZone) -> Unit) = withContext(NonCancellable) {
    mutex.withLock {
      val now = clock.now()
      val zone = timeZoneProvider.current()
      reset.reportingUnsetReminders {
        unlockTakeover.takeOverOnce(zone)
        reset.catchUp(now, zone)
        work(now, zone)
      }
    }
  }

  private suspend fun handleTapOn(
    reminder: ShownReminder,
    work: suspend (now: Instant, zone: TimeZone) -> Unit,
  ) = handle { now, zone ->
    if (reminder.restoreId == stateStore.readMark().restoreId) work(now, zone) else alarms.reschedule(now, zone)
  }

  private suspend fun answerAll(
    reminder: ShownReminder,
    toIntake: (Dose, Instant) -> Intake,
  ) {
    answering.withLock {
      var intakes = emptyList<Intake>()
      handleTapOn(reminder) { now, zone ->
        intakes = doses.value.reminderDosesDue(reminder.dueAt, now, zone).map { dose -> toIntake(dose, now) }
        if (intakes.isEmpty()) alarms.reschedule(now, zone)
      }
      intakeRepository.value.recordAll(intakes)
    }
  }

  companion object {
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
  val wakeAt = snoozeEndAfter(now)
  return ActiveReminder(dueAt = dueAt, phase = ReminderPhase.Snoozed(wakeAt), isSnoozed = true)
    .takeIf { reminderDosesDue(dueAt, now, zone).hasAnyStillDueAt(wakeAt) }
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
