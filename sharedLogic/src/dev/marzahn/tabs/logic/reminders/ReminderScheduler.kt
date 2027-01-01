package dev.marzahn.tabs.logic.reminders

import kotlinx.coroutines.CancellationException

interface ReminderScheduler {
  val exactAlarmsAllowed: Boolean
  suspend fun reschedule()
}

suspend fun ReminderScheduler.tryReschedule(): Boolean = succeeds { reschedule() }

@Suppress("TooGenericExceptionCaught")
internal suspend fun succeeds(work: suspend () -> Unit): Boolean =
  try {
    work()
    true
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    false
  }
