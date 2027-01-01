package dev.marzahn.tabs.logic.reminders

import dev.marzahn.tabs.logic.doses.truncateToMinute
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

val SNOOZE_LENGTH = 30.minutes

fun interface ReminderSnooze {
  suspend fun snooze(dueAt: LocalDateTime): Instant?
}

fun snoozeEndAfter(now: Instant): Instant = truncateToMinute(now) + SNOOZE_LENGTH
