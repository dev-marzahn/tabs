package dev.marzahn.tabs.ui.snooze

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.reminders.hasAnyStillDueAt
import dev.marzahn.tabs.logic.reminders.snoozeEndAfter
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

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
    val due = unanswered.filter { it.isDueAt(now) }.map { it.dose }
    val dueRefs = due.map { it.ref }.toSet()
    val stillUnanswered = lastRequest.unansweredWhenChecked intersect unanswered.map { it.dose.ref }.toSet()
    return SnoozeCheck(
      request = lastRequest.copy(unansweredWhenChecked = stillUnanswered + dueRefs),
      due = dueRefs,
      isOffered = reminderPermissions.currentState().notificationsGranted &&
        due.hasAnyStillDueAt(snoozeEndAfter(now)),
    )
  }
}
