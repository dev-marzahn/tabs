package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderStateStoreTest {
  @Test
  fun roundTripsAllReminderPhases() {
    val storage = InMemoryReminderStateStorage()
    val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})
    val reminders = listOf(
      ActiveReminder(
        dueAt = LocalDateTime(2026, 12, 15, 8, 0),
        phase = ReminderPhase.Repeating(
          repeatsSent = 0,
          nextRepeatAt = Instant.parse("2026-12-15T08:10:00Z"),
        ),
      ),
      ActiveReminder(
        dueAt = LocalDateTime(2026, 12, 15, 9, 0),
        phase = ReminderPhase.Snoozed(wakeAt = Instant.parse("2026-12-15T09:15:00Z")),
        isSnoozed = true,
      ),
      ActiveReminder(
        dueAt = LocalDateTime(2026, 12, 15, 10, 0),
        phase = ReminderPhase.Silent,
        isSnoozed = true,
      ),
    )

    store.writeAll(reminders)

    assertEquals(reminders, store.readAll())
  }

  @Test
  fun clearsAndReportsCorruptOrLegacyJson() {
    val storage = InMemoryReminderStateStorage(raw = """[{"fireAtEpochMillis":123}]""")
    var corruptCount = 0
    val store = SharedPreferencesReminderStateStore(
      storage = storage,
      onCorruptState = { corruptCount += 1 },
    )

    val loaded = store.readAll()

    assertTrue(loaded.isEmpty())
    assertEquals(1, corruptCount)
    assertNull(storage.raw)
  }

  @Test
  fun clearsAndReportsMalformedDueAtTimestamp() {
    val storage = InMemoryReminderStateStorage(
      raw = """[{"dueAt":"not-a-timestamp","phase":{"type":"silent"}}]""",
    )
    var corruptCount = 0
    val store = SharedPreferencesReminderStateStore(
      storage = storage,
      onCorruptState = { corruptCount += 1 },
    )

    val loaded = store.readAll()

    assertTrue(loaded.isEmpty())
    assertEquals(1, corruptCount)
    assertNull(storage.raw)
  }

  @Test
  fun clearsAndReportsMalformedInstantTimestamp() {
    val storage = InMemoryReminderStateStorage(
      raw = """[{"dueAt":"2026-12-15T08:00","phase":{"type":"snoozed","wakeAt":"bad-instant"}}]""",
    )
    var corruptCount = 0
    val store = SharedPreferencesReminderStateStore(
      storage = storage,
      onCorruptState = { corruptCount += 1 },
    )

    val loaded = store.readAll()

    assertTrue(loaded.isEmpty())
    assertEquals(1, corruptCount)
    assertNull(storage.raw)
  }

  @Test
  fun legacyActiveReminderWithoutShownDoseCountDeserializesCleanly() {
    val storage = InMemoryReminderStateStorage(
      raw = """[{"dueAt":"2026-12-15T08:00","phase":{"type":"silent"},"isSnoozed":false}]""",
    )
    val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})

    val loaded = store.readAll()

    assertEquals(
      listOf(
        ActiveReminder(
          dueAt = LocalDateTime(2026, 12, 15, 8, 0),
          phase = ReminderPhase.Silent,
          isSnoozed = false,
          shownDoseCount = 0,
        ),
      ),
      loaded,
    )
  }

  @Test
  fun advancesPhasesThroughSnoozeRepeatsAndSilent() {
    val t1 = Instant.parse("2026-12-15T08:25:00Z")
    val t2 = Instant.parse("2026-12-15T08:35:00Z")
    val t3 = Instant.parse("2026-12-15T08:45:00Z")
    val t4 = Instant.parse("2026-12-15T08:55:00Z")

    val snoozed = ReminderPhase.Snoozed(wakeAt = Instant.parse("2026-12-15T08:15:00Z"))
    val afterWake = snoozed.advanceAfterFire(t1, maxRepeats = 3)
    assertEquals(ReminderPhase.Repeating(repeatsSent = 0, nextRepeatAt = t1), afterWake)

    val afterRepeat1 = afterWake.advanceAfterFire(t2, maxRepeats = 3)
    assertEquals(ReminderPhase.Repeating(repeatsSent = 1, nextRepeatAt = t2), afterRepeat1)

    val afterRepeat2 = afterRepeat1.advanceAfterFire(t3, maxRepeats = 3)
    assertEquals(ReminderPhase.Repeating(repeatsSent = 2, nextRepeatAt = t3), afterRepeat2)

    val afterRepeat3 = afterRepeat2.advanceAfterFire(t4, maxRepeats = 3)
    assertEquals(ReminderPhase.Silent, afterRepeat3)
    assertEquals(ReminderPhase.Silent, afterRepeat3.advanceAfterFire(t4, maxRepeats = 3))
  }

  @Test
  fun anUnreadableRestoreMarkIsReportedOnceAndLeavesTheWholeResetToDo() {
    val storage = InMemoryReminderStateStorage(
      rawMark = """{"restoreId":7,"resetStep":{"type":"set","caughtUpTo":"bad-instant"}}""",
    )
    var corruptCount = 0
    val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = { corruptCount += 1 })

    val mark = store.readMark()

    assertEquals(ResetStep.ClearOldReminders, mark.resetStep)
    assertEquals(mark, store.readMark())
    assertEquals(1, corruptCount)
  }

  @Test
  fun aRestoreMarkFromBeforeDeviceRestoresHoldsNoDosesReminderBack() {
    val storage = InMemoryReminderStateStorage(
      rawMark = """{"restoreId":7,"resetStep":{"type":"set","caughtUpTo":"2026-12-15T08:00:30Z"}}""",
    )
    val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = { error("Unreadable") })

    val step = ResetStep.SetReminders(caughtUpTo = Instant.parse("2026-12-15T08:00:30Z"))
    assertEquals(RestoreMark(7, step, remindersFrom = Instant.DISTANT_PAST), store.readMark())
  }

  @Test
  fun theNextAlarmIsKnownAtTheNextStartUntilNoneIsSet() {
    val storage = InMemoryReminderStateStorage()
    fun storeAtAStart() = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})
    val nextAlarm = ZonedInstant(Instant.parse("2026-12-15T08:00:00Z"), TimeZone.of("Asia/Kathmandu"))

    storeAtAStart().writeNextAlarm(nextAlarm)
    assertEquals(nextAlarm, storeAtAStart().readNextAlarm())

    storeAtAStart().writeNextAlarm(null)
    assertNull(storeAtAStart().readNextAlarm())
  }

  @Test
  fun aNextAlarmWithoutAKnownTimeZoneIsReadInThePhonesOwn() {
    val at = Instant.parse("2026-12-15T08:00:00Z")
    for (zoneId in listOf(null, "Nowhere/Unknown")) {
      val storage = InMemoryReminderStateStorage()
      storage.writeRawNextAlarm(RawNextAlarm(at.toEpochMilliseconds(), zoneId))
      val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})

      assertEquals(ZonedInstant(at, TimeZone.currentSystemDefault()), store.readNextAlarm())
    }
  }

  @Test
  fun aRestoreMarkIsReadBackAtTheNextStartAndOneThatCantBeSavedIsRefused() = runBlocking<Unit> {
    val storage = InMemoryReminderStateStorage()
    val store = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})
    val setReminders = ResetStep.SetReminders(caughtUpTo = Instant.parse("2026-12-15T08:00:30Z"))
    val marks = listOf(
      RestoreMark(restoreId = 7, resetStep = ResetStep.ClearOldReminders, remindersFrom = Instant.DISTANT_FUTURE),
      RestoreMark(restoreId = 7, resetStep = setReminders, remindersFrom = Instant.parse("2026-12-15T08:00:00Z")),
      RestoreMark(restoreId = 7),
    )

    for (mark in marks) {
      store.saveDurably(mark, emptyList())

      val nextStart = SharedPreferencesReminderStateStore(storage = storage, onCorruptState = {})
      assertEquals(mark, nextStart.readMark())
    }
    storage.isFull = true
    assertFailsWith<IllegalStateException> { store.saveDurably(RestoreMark(restoreId = 8), emptyList()) }
  }
}
