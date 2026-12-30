package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ActiveRemindersTest {

  @Test
  fun showingDueTimesReturnsOnlyVisibleRemindersAndExcludesSnoozed() {
    val visible = LocalDateTime(2026, 12, 14, 23, 0)
    val snoozed = LocalDateTime(2026, 12, 14, 22, 0)
    val store = SharedPreferencesReminderStateStore(
      storage = InMemoryReminderStateStorage(),
      onCorruptState = {},
    )
    store.writeAll(
      listOf(
        ActiveReminder(
          dueAt = visible,
          phase = ReminderPhase.Repeating(
            repeatsSent = 0,
            nextRepeatAt = Instant.parse("2026-12-14T23:10:00Z"),
          ),
        ),
        ActiveReminder(
          dueAt = snoozed,
          phase = ReminderPhase.Snoozed(wakeAt = Instant.parse("2026-12-14T22:15:00Z")),
          isSnoozed = true,
        ),
      ),
    )

    assertEquals(setOf(visible), store.showingDueTimes())
  }
}
