package dev.marzahn.tabs.logic.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.dateOfDayBefore
import dev.marzahn.tabs.logic.doses.doseOrder
import dev.marzahn.tabs.logic.doses.dosesOn
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

suspend fun Doses.reminderDosesDue(
  dueAt: LocalDateTime,
  now: Instant,
  timeZone: TimeZone,
): List<Dose> =
  forDate(dueAt.date, timeZone)
    .filter { it.isDueAt(now) && it.dose.fireAt.toLocalDateTime(timeZone) == dueAt }
    .map { it.dose }

suspend fun Doses.remindersWithDosesDueOrAhead(
  now: Instant,
  until: Instant,
  timeZone: TimeZone,
): List<ReminderGroup> {
  val earliestDateStillDue = now.dateOfDayBefore(timeZone)
  val dates = (earliestDateStillDue..until.toLocalDateTime(timeZone).date).toList()
  val intakes = source.loadIntakes(dates.first(), dates.last())
  return dosesOn(source.loadVersions(), dates, timeZone, intakes)
    .filter { it.ref !in intakes && it.isStillDueAt(now) && it.fireAt <= until }
    .sortedWith(doseOrder)
    .groupBy { it.fireAt.toLocalDateTime(timeZone) }
    .map { (dueAt, doses) -> ReminderGroup(dueAt = dueAt, fireAt = doses.first().fireAt, doses = doses) }
}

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
