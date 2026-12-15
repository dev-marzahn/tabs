package dev.marzahn.tabs.logic.reminders

interface ReminderScheduler {
  val exactAlarmsAllowed: Boolean
  suspend fun reschedule()
}
