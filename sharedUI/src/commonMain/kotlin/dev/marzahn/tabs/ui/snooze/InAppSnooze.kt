package dev.marzahn.tabs.ui.snooze

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.reminders.ReminderSnooze
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class SnoozeRequest(val dueAt: LocalDateTime, val unansweredWhenChecked: Set<DoseRef>)

class InAppSnooze(
  private val doses: Doses,
  private val reminderSnooze: ReminderSnooze,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val notices: SnoozeNotices,
) {
  suspend fun snooze(request: SnoozeRequest): SnoozeResult {
    notices.forget(request.dueAt)
    val timeZone = timeZoneProvider.current()
    val unanswered = runCatchingNonCancellation { doses.unansweredAt(request.dueAt, timeZone) }
      .getOrElse { return SnoozeResult.Failed(alreadyMissed = emptyList()) }
      .map { it.dose }
      .filter { it.ref in request.unansweredWhenChecked }
    val now = clock.now()
    val (due, missed) = unanswered.partition { it.isStillDueAt(now) }
    val alreadyMissed = missed.map { it.medication.displayLabel() }
    return when {
      unanswered.isEmpty() -> SnoozeResult.AlreadyAnswered(request.unansweredWhenChecked.size)
      due.isEmpty() -> SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed)
      else -> snoozeDue(request.dueAt, due, alreadyMissed, timeZone)
    }
  }

  private suspend fun snoozeDue(
    dueAt: LocalDateTime,
    due: List<Dose>,
    alreadyMissed: List<String>,
    timeZone: TimeZone,
  ): SnoozeResult {
    val backAt = runCatchingNonCancellation { reminderSnooze.snooze(dueAt) }
      .getOrElse { return SnoozeResult.Failed(alreadyMissed) }
    return if (backAt == null) {
      SnoozeResult.TooLate(due.map { it.missedSoon(timeZone) }, alreadyMissed)
    } else {
      val (dueThen, missedBefore) = due.partition { it.isStillDueAt(backAt) }
      SnoozeResult.Snoozed(
        backAt = backAt.toLocalDateTime(timeZone).time,
        dosesDueThen = dueThen.size,
        missedBefore = missedBefore.map { it.missedSoon(timeZone) },
        alreadyMissed = alreadyMissed,
      )
    }
  }
}

internal suspend fun Doses.unansweredAt(dueAt: LocalDateTime, timeZone: TimeZone): List<DoseStatus> =
  statusesAt(dueAt.toInstant(timeZone), timeZone).filter { it.intake == null }

private fun Dose.missedSoon(timeZone: TimeZone) =
  DoseMissedSoon(medication.displayLabel(), missedAt.toLocalDateTime(timeZone).time)
