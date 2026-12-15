package dev.marzahn.tabs.logic.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseStatus
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

fun Dose.isStillDueAt(now: Instant): Boolean = now < missedAt

fun DoseStatus.isStillDueAt(now: Instant): Boolean = intake == null && dose.isStillDueAt(now)

suspend fun Doses.stillDueAt(
  dueAt: LocalDateTime,
  now: Instant,
  timeZone: TimeZone,
): List<Dose> =
  forDate(dueAt.date, timeZone)
    .filter { it.isStillDueAt(now) && it.dose.fireAt.toLocalDateTime(timeZone) == dueAt }
    .map { it.dose }

fun List<Dose>.hasAnyStillDueAt(instant: Instant): Boolean = any { it.isStillDueAt(instant) }

fun List<Dose>.earliestMissedAt(): Instant? = minOfOrNull { it.missedAt }

fun ReminderPhase.cappedByMissedAt(stillDue: List<Dose>): ReminderPhase = when (this) {
  is ReminderPhase.Repeating -> if (stillDue.hasAnyStillDueAt(nextRepeatAt)) this else ReminderPhase.Silent
  is ReminderPhase.Snoozed -> this
  ReminderPhase.Silent -> this
}

fun ReminderPhase.reconcileWith(stillDue: List<Dose>): ReminderPhase? = when (this) {
  is ReminderPhase.Snoozed -> if (stillDue.hasAnyStillDueAt(wakeAt)) this else null
  is ReminderPhase.Repeating, ReminderPhase.Silent -> cappedByMissedAt(stillDue)
}
