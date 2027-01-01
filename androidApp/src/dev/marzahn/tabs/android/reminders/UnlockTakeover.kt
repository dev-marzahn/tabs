package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.datetime.TimeZone

internal class UnlockTakeover(
  private val stateStore: ReminderStateStore,
  private val changesBeforeUnlock: ChangesBeforeUnlock,
) {
  suspend fun takeOverOnce(zone: TimeZone) {
    val changed = changesBeforeUnlock.changedReminders() ?: return
    if (changed.changeId == stateStore.readTakenOverChange()) return
    takeOver(changed.reminders, zone)
    stateStore.writeTakenOverChange(changed.changeId)
  }

  private fun takeOver(listed: List<ListedReminder>, zone: TimeZone) {
    val earlier = stateStore.readAll().associateBy { it.dueAt }
    val changed = listed.mapNotNull { reminder ->
      reminder.status.toPhase()?.let { phase ->
        ActiveReminder(reminder.dueAt, phase, isSnoozed = earlier[reminder.dueAt]?.isSnoozed ?: false)
      }
    }
    val notListed = earlier - listed.mapTo(mutableSetOf()) { it.dueAt }
    stateStore.writeAll(notListed.values + changed)
    listed.remindedUntil(zone)?.let { stateStore.writeNextAlarm(ZonedInstant(it, zone)) }
  }
}

private fun ListedStatus.toPhase(): ReminderPhase? = when (this) {
  is ListedStatus.Shown -> ReminderPhase.Repeating(nextRepeatAt)
  is ListedStatus.Snoozed -> ReminderPhase.Snoozed(until)
  ListedStatus.NotShownYet, ListedStatus.StaysAway -> null
}
