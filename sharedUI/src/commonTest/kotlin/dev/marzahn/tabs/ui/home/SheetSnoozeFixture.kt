package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.firstrun.allGranted
import dev.marzahn.tabs.ui.snooze.InAppSnooze
import dev.marzahn.tabs.ui.snooze.SnoozeAvailability
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.test.FakeReminderSnooze
import kotlin.time.Clock

internal class SheetSnoozeFixture(
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  val reminderSnooze = FakeReminderSnooze(doses, clock, timeZoneProvider)
  val inAppSnooze = InAppSnooze(doses, reminderSnooze, clock, timeZoneProvider)
  val notices = SnoozeNotices()

  fun doseSheetSnooze(permissions: ReminderPermissions = FakeReminderPermissions(allGranted())) = DoseSheetSnooze(
    availability = SnoozeAvailability(doses, permissions, clock),
    timeZoneProvider = timeZoneProvider,
    inAppSnooze = inAppSnooze,
    notices = notices,
  )
}
