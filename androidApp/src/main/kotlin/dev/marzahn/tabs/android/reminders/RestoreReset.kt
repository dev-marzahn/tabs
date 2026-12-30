package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.backup.PassedDoses
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

internal class RestoreReset(
  private val stateStore: ReminderStateStore,
  private val notifier: ReminderNotifier,
  private val reconciler: ReminderReconciler,
) {
  private val _restoreWithUnsetReminders = MutableStateFlow<Int?>(null)
  val restoreWithUnsetReminders: StateFlow<Int?> = _restoreWithUnsetReminders.asStateFlow()

  suspend fun replaceUnderNewMark(passedDoses: PassedDoses, replaceData: suspend (restoreId: Int) -> Unit) {
    val before = stateStore.readMark()
    val mark = RestoreMark.forNewReset(passedDoses)
    var replaced = false
    try {
      stateStore.saveDurably(mark, stateStore.readAll())
      replaceData(mark.restoreId)
      replaced = true
    } finally {
      if (!replaced) stateStore.writeMark(before)
    }
  }

  suspend fun catchUp(now: Instant, zone: TimeZone) {
    val mark = stateStore.readMark()
    val (kept, since) = when (val step = mark.resetStep) {
      null -> return
      ResetStep.ClearOldReminders -> {
        notifier.cancelAll()
        emptyList<ActiveReminder>() to mark.remindersFrom
      }
      is ResetStep.SetReminders -> stateStore.readAll() to maxOf(step.caughtUpTo, mark.remindersFrom)
    }
    val missed = reconciler.missedToFireOnce(kept, remindedUntil = ZonedInstant(since, zone), now, zone)
    stateStore.saveDurably(mark.copy(resetStep = ResetStep.SetReminders(caughtUpTo = now)), kept + missed)
    stateStore.writeAll(kept + reconciler.processDue(missed, now, zone, Repost.IfDosesChanged))
    stateStore.writeNextAlarm(null)
  }

  fun onRemindersSet(now: Instant) {
    val mark = stateStore.readMark()
    stateStore.writeMark(mark.copy(resetStep = null, remindersFrom = minOf(mark.remindersFrom, now)))
    _restoreWithUnsetReminders.value = null
  }

  @Suppress("TooGenericExceptionCaught")
  suspend fun reportingUnsetReminders(work: suspend () -> Unit) {
    try {
      work()
    } catch (failure: Throwable) {
      val mark = stateStore.readMark()
      if (mark.resetStep != null) _restoreWithUnsetReminders.value = mark.restoreId
      throw failure
    }
  }
}
