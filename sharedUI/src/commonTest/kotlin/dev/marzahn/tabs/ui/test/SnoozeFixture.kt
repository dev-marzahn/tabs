package dev.marzahn.tabs.ui.test

import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.ui.dose.DoseAnswerSnooze
import dev.marzahn.tabs.ui.firstrun.FakeReminderPermissions
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.firstrun.allGranted
import dev.marzahn.tabs.ui.home.DoseSheetSnooze
import dev.marzahn.tabs.ui.snooze.InAppSnooze
import dev.marzahn.tabs.ui.snooze.SnoozeAvailability
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import kotlin.time.Clock

internal class SnoozeFixture(
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val screenWrites: ScreenWrites,
) {
  val reminderSnooze = FakeReminderSnooze(doses, clock, timeZoneProvider, screenWrites)
  val notices = SnoozeNotices()
  val inAppSnooze = InAppSnooze(doses, reminderSnooze, clock, timeZoneProvider, notices)
  val unreadResult: SnoozeResult?
    get() = notices.unread.value.takeIf { it.isNotEmpty() }?.single()?.result

  fun doseSheetSnooze(permissions: ReminderPermissions = FakeReminderPermissions(allGranted())) = DoseSheetSnooze(
    availability = SnoozeAvailability(doses, permissions, clock),
    timeZoneProvider = timeZoneProvider,
    inAppSnooze = inAppSnooze,
    notices = notices,
    screenWrites = screenWrites,
  )

  fun doseAnswerSnooze(permissions: ReminderPermissions = FakeReminderPermissions(allGranted())) =
    DoseAnswerSnooze(SnoozeAvailability(doses, permissions, clock), inAppSnooze, notices)
}
