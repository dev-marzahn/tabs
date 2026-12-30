package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class ChangedReminders(val changeId: Int, val reminders: List<ListedReminder>)

fun interface ChangesBeforeUnlock {
  suspend fun changedReminders(): ChangedReminders?
}

class RemindersBeforeUnlock(
  private val reminderList: ReminderList,
  private val alarmGateway: ReminderAlarmGateway,
  private val notifier: BeforeUnlockNotifier,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val firstUnlock: FirstUnlock,
) : ChangesBeforeUnlock, RemindersToAdjust<Boolean> {
  private val mutex = Mutex()

  override suspend fun reschedule(): Boolean = showDueSincePassedAlarm()

  override suspend fun rescheduleUnlessAlarmPassed(): Boolean = whileLocked { listed, now ->
    if (listed.passedAlarm(now) == null) advance(listed, now)
  }

  override suspend fun catchUpAfterGap(): Boolean = whileLocked { listed, now -> advance(listed, now) }

  suspend fun swipeAway(dueAt: LocalDateTime): Boolean = showDueSincePassedAlarm { reminder ->
    if (reminder.dueAt == dueAt) reminder.copy(status = ListedStatus.StaysAway) else reminder
  }

  override suspend fun changedReminders(): ChangedReminders? = mutex.withLock {
    val listed = reminderList.read()
    listed.changeBeforeUnlock?.let { ChangedReminders(changeId = it, listed.reminders) }
  }

  private suspend fun showDueSincePassedAlarm(change: (ListedReminder) -> ListedReminder = { it }): Boolean =
    whileLocked { listed, now -> advance(listed, now, listed.passedAlarm(now), change) }

  private suspend fun whileLocked(work: suspend (ListedReminders, now: Instant) -> Unit): Boolean = mutex.withLock {
    if (firstUnlock.hasHappened()) return@withLock false
    work(reminderList.read(), clock.now())
    true
  }

  private suspend fun advance(
    listed: ListedReminders,
    now: Instant,
    passedAlarm: Instant? = null,
    change: (ListedReminder) -> ListedReminder = { it },
  ) {
    val zone = timeZoneProvider.current()
    val before = listed.reminders
    val after = before.map(change).mapNotNull(ListCatchUp(notifier, now, zone, passedAlarm)::advance)
    (before.dueTimesShowing() - after.dueTimesShowing()).forEach(notifier::cancel)
    val nextAlarm = after.nextAlarm(zone)
    if (nextAlarm != null) alarmGateway.schedule(nextAlarm.toEpochMilliseconds()) else alarmGateway.cancel()
    val changeBeforeUnlock = if (after == before) listed.changeBeforeUnlock else Random.nextInt()
    val advanced = ListedReminders(after, nextAlarm, changeBeforeUnlock)
    if (advanced != listed) reminderList.write(advanced)
  }
}

private fun ListedReminders.passedAlarm(now: Instant): Instant? = nextAlarm?.takeIf { it <= now }

private class ListCatchUp(
  private val notifier: BeforeUnlockNotifier,
  private val now: Instant,
  private val zone: TimeZone,
  private val passedAlarm: Instant?,
) {
  fun advance(reminder: ListedReminder): ListedReminder? {
    val stillDue = reminder.dosesMissedAt.filter { it.toInstant(zone) > now }
    return when {
      reminder.dueAt.toInstant(zone) > now -> reminder.copy(status = ListedStatus.NotShownYet)
      stillDue.isEmpty() -> null
      else -> reminder.copy(dosesMissedAt = stillDue).let { it.copy(status = it.nextStatus()) }
    }
  }

  private fun ListedReminder.nextStatus(): ListedStatus = when (status) {
    ListedStatus.NotShownYet -> if (isFromTodayOrThePassedAlarm()) fire() else ListedStatus.StaysAway
    is ListedStatus.Shown -> keepShowing(nextRepeatAt = minOf(status.nextRepeatAt, nextRepeatAfter(now)))
    is ListedStatus.Snoozed -> keepSnoozed(until = minOf(status.until, snoozeEndAfter(now)))
    ListedStatus.StaysAway -> ListedStatus.StaysAway
  }

  private fun ListedReminder.isFromTodayOrThePassedAlarm(): Boolean =
    dueAt.date == now.toLocalDateTime(zone).date || (passedAlarm != null && dueAt.toInstant(zone) >= passedAlarm)

  private fun ListedReminder.keepShowing(nextRepeatAt: Instant): ListedStatus {
    if (nextRepeatAt <= now) return fire()
    notifier.show(dueAt, dosesMissedAt.size, alert = false)
    return ListedStatus.Shown(nextRepeatAt)
  }

  private fun ListedReminder.keepSnoozed(until: Instant): ListedStatus = when {
    until <= now -> fire()
    dosesMissedAt.any { it.toInstant(zone) > until } -> ListedStatus.Snoozed(until)
    else -> ListedStatus.StaysAway
  }

  private fun ListedReminder.fire(): ListedStatus {
    notifier.show(dueAt, dosesMissedAt.size, alert = true)
    return ListedStatus.Shown(nextRepeatAfter(now))
  }
}

private fun List<ListedReminder>.dueTimesShowing(): Set<LocalDateTime> =
  filter { it.status is ListedStatus.Shown }.mapTo(mutableSetOf()) { it.dueAt }

internal fun List<ListedReminder>.remindedUntil(zone: TimeZone): Instant? {
  val endOfList = maxOfOrNull { it.dueAt }?.let { it.toInstant(zone) + 1.minutes }
  return listOfNotNull(nextAlarm(zone), endOfList).minOrNull()
}

private fun List<ListedReminder>.nextAlarm(zone: TimeZone): Instant? = mapNotNull { it.nextAlarm(zone) }.minOrNull()

private fun ListedReminder.nextAlarm(zone: TimeZone): Instant? = when (status) {
  ListedStatus.NotShownYet -> dueAt.toInstant(zone)
  is ListedStatus.Shown -> minOf(status.nextRepeatAt, dosesMissedAt.min().toInstant(zone))
  is ListedStatus.Snoozed -> status.until
  ListedStatus.StaysAway -> null
}
