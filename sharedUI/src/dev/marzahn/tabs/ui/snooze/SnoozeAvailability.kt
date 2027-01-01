package dev.marzahn.tabs.ui.snooze

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.snoozeEndAfter
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

data class SnoozeOffer(val request: SnoozeRequest, val dueCount: Int)

data class SnoozeCheck(val request: SnoozeRequest, val due: Set<DoseRef>, val isOffered: Boolean) {
  val offer: SnoozeOffer?
    get() = if (isOffered) SnoozeOffer(request, due.size) else null
}

class SnoozeAvailability(
  private val doses: Doses,
  private val reminderPermissions: ReminderPermissions,
  private val clock: Clock,
) {
  suspend fun check(lastRequest: SnoozeRequest, timeZone: TimeZone): SnoozeCheck {
    val unanswered = doses.unansweredAt(lastRequest.dueAt, timeZone)
    val now = clock.now()
    val due = unanswered.dosesDueAt(now)
    val dueRefs = due.map { it.ref }.toSet()
    val stillUnanswered = lastRequest.unansweredWhenChecked intersect unanswered.map { it.dose.ref }.toSet()
    return SnoozeCheck(
      request = lastRequest.copy(unansweredWhenChecked = stillUnanswered + dueRefs),
      due = dueRefs,
      isOffered = canSnooze(due, now),
    )
  }

  fun canSnooze(statuses: List<DoseStatus>): Boolean {
    val now = clock.now()
    return canSnooze(statuses.dosesDueAt(now), now)
  }

  private fun canSnooze(due: List<Dose>, now: Instant): Boolean =
    reminderPermissions.currentState().notificationsGranted && due.hasAnyStillDueAt(snoozeEndAfter(now))
}

private fun List<DoseStatus>.dosesDueAt(now: Instant): List<Dose> = filter { it.isDueAt(now) }.map { it.dose }
