package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.ui.common.launchTapToItsEnd
import dev.marzahn.tabs.ui.snooze.InAppSnooze
import dev.marzahn.tabs.ui.snooze.SnoozeAvailability
import dev.marzahn.tabs.ui.snooze.SnoozeCheck
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.toLocalDateTime

class DoseSheetSnooze(
  private val availability: SnoozeAvailability,
  private val timeZoneProvider: TimeZoneProvider,
  private val inAppSnooze: InAppSnooze,
  private val notices: SnoozeNotices,
  private val screenWrites: ScreenWrites,
) {
  suspend fun check(sheetDose: Dose, lastRequest: SnoozeRequest?): SnoozeCheck {
    val timeZone = timeZoneProvider.current()
    val request = lastRequest
      ?: SnoozeRequest(sheetDose.fireAt.toLocalDateTime(timeZone), unansweredWhenChecked = emptySet())
    return availability.check(request, timeZone)
  }

  fun launchIn(scope: CoroutineScope, request: SnoozeRequest) {
    scope.launchTapToItsEnd(screenWrites) { notices.post(request.dueAt, inAppSnooze.snooze(request)) }
  }
}
