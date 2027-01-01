package dev.marzahn.tabs.logic.reminders

import kotlinx.datetime.LocalDateTime

fun interface ActiveReminders {
  fun showingDueTimes(): Set<LocalDateTime>
}
