package dev.marzahn.tabs.android.home

import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.reminders.snoozeEndAfter
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.home.DoseSheetSnooze
import dev.marzahn.tabs.ui.snooze.InAppSnooze
import dev.marzahn.tabs.ui.snooze.SnoozeAvailability
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import kotlin.time.Clock

internal fun doseSheetSnooze(
  doses: Doses,
  permissions: ReminderPermissions,
  clock: Clock,
  timeZoneProvider: TimeZoneProvider,
  transactionRunner: TransactionRunner,
): DoseSheetSnooze {
  val notices = SnoozeNotices()
  return DoseSheetSnooze(
    availability = SnoozeAvailability(doses, permissions, clock),
    timeZoneProvider = timeZoneProvider,
    inAppSnooze = InAppSnooze(
      doses = doses,
      reminderSnooze = { snoozeEndAfter(clock.now()) },
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      notices = notices,
    ),
    notices = notices,
    screenWrites = ScreenWrites(transactionRunner, lastRestoreId = 0),
  )
}
