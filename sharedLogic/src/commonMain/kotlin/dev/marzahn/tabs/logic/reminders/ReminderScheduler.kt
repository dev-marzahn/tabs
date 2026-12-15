package dev.marzahn.tabs.logic.reminders

import kotlinx.coroutines.CancellationException

interface ReminderScheduler {
  val exactAlarmsAllowed: Boolean
  suspend fun reschedule()
}

@Suppress("TooGenericExceptionCaught")
suspend fun ReminderScheduler.tryReschedule(): Boolean =
  try {
    reschedule()
    true
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    false
  }
