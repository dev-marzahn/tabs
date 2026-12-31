package dev.marzahn.tabs.android.reminders

import android.content.Intent
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RemindersBeforeUnlockTest {
  private val list = InMemoryReminderList()
  private var zone: TimeZone = TimeZone.UTC
  private val harness = ReminderCoordinatorTest.createHarness(
    initialNow = Instant.parse("2026-12-15T06:00:00Z"),
    zoneProvider = TimeZoneProvider { zone },
    reminderList = list,
  )
  private val shade = FakeBeforeUnlockNotifier()
  private var isUnlocked = false
  private val beforeUnlock = RemindersBeforeUnlock(
    reminderList = list,
    alarmGateway = harness.alarmGateway,
    notifier = shade,
    clock = harness.clock,
    timeZoneProvider = { zone },
    firstUnlock = { isUnlocked },
  )
  private val firstDay = LocalDate(2026, 12, 15)
  private val eightAm = LocalDateTime(firstDay, LocalTime(8, 0))
  private val eightPm = LocalDateTime(firstDay, LocalTime(20, 0))
  private val tenToMidnight = LocalDateTime(firstDay, LocalTime(23, 50))
  private val minuteToMidnight = LocalDateTime(firstDay, LocalTime(23, 59))

  @Test
  fun aReminderFiresAtItsMinuteAndEveryTenMinutesUntilItsDosesAreMissed() = runBlocking {
    addDaily("Examplin", LocalTime(23, 30))
    addDaily("Sampline", LocalTime(23, 30))
    val dueAt = LocalDateTime(firstDay, LocalTime(23, 30))
    restartAt("2026-12-15T23:00:00Z")
    assertEquals(emptyList(), shade.shown)

    ringAt("2026-12-15T23:30:00Z")
    ringAt("2026-12-15T23:40:00Z")
    ringAt("2026-12-15T23:50:00Z")
    assertEquals(List(3) { ShownBeforeUnlock(dueAt, doseCount = 2, alert = true) }, shade.shown)

    ringAt("2026-12-16T00:00:00Z")
    assertEquals(emptySet(), shade.showing)
    assertNextAlarm("2026-12-16T23:30:00Z")
  }

  @Test
  fun theUnlockUpdatesAReminderWithoutSoundAndItsRepeatsKeepTheirTimes() = runBlocking {
    addDaily("Examplin", eightAm.time)
    restartAt("2026-12-15T07:56:00Z")
    ringAt("2026-12-15T08:00:00Z")

    unlockAt("2026-12-15T08:05:00Z")

    assertEquals(listOf(eightAm to false), shownSinceTheUnlock())
    assertNextAlarm("2026-12-15T08:10:00Z")
  }

  @Test
  fun aRepeatThatRingsAtTheUnlockSoundsOnce() = runBlocking {
    addDaily("Examplin", eightAm.time)
    restartAt("2026-12-15T07:56:00Z")
    ringAt("2026-12-15T08:00:00Z")

    val coordinator = unlockAt("2026-12-15T08:10:00Z")
    assertFalse(beforeUnlock.reschedule())
    coordinator.onAlarmFired()

    assertEquals(listOf(eightAm to true), shownSinceTheUnlock())
    assertNextAlarm("2026-12-15T08:20:00Z")
  }

  @Test
  fun aReminderSwipedAwayBeforeTheUnlockStaysAway() = runBlocking {
    addDaily("Examplin", eightAm.time)
    restartAt("2026-12-15T07:56:00Z")
    ringAt("2026-12-15T08:00:00Z")

    beforeUnlock.swipeAway(eightAm)
    assertNextAlarm("2026-12-16T08:00:00Z")
    restartAt("2026-12-15T08:20:00Z")
    unlockAt("2026-12-15T08:30:00Z")

    assertEquals(1, shade.shown.size)
    assertEquals(emptyList(), shownSinceTheUnlock())
    assertNextAlarm("2026-12-16T08:00:00Z")
  }

  @Test
  fun yesterdayEveningsReminderMissedWhileThePhoneWasOffFiresAndRepeatsUntilTheMorningDose() = runBlocking {
    addDosesInTheMorningAndEvening()

    restartAt("2026-12-16T00:30:00Z")
    generateSequence(Instant.parse("2026-12-16T00:40:00Z")) { it + 10.minutes }
      .takeWhile { it < Instant.parse("2026-12-16T08:00:00Z") }
      .forEach { ringAt("$it") }

    assertEquals(setOf(ShownBeforeUnlock(eightPm, doseCount = 1, alert = true)), shade.shown.toSet())
    assertEquals(setOf(eightPm), shade.showing)
    ringAt("2026-12-16T08:00:00Z")
    assertEquals(setOf(LocalDateTime(2026, 12, 16, 8, 0)), shade.showing)
  }

  @Test
  fun yesterdayEveningsReminderFiredBeforeTheUnlockDoesNotFireAgainAtTheUnlock() = runBlocking {
    addDosesInTheMorningAndEvening()
    restartAt("2026-12-16T00:30:00Z")

    unlockAt("2026-12-16T00:35:00Z")

    assertEquals(listOf(ShownBeforeUnlock(eightPm, doseCount = 1, alert = true)), shade.shown)
    assertEquals(listOf(eightPm to false), shownSinceTheUnlock())
    assertNextAlarm("2026-12-16T00:40:00Z")
  }

  @Test
  fun yesterdayEveningsReminderSwipedAwayBeforeTheRestartStaysAway() = runBlocking {
    addDosesInTheMorningAndEvening()
    harness.fireAlarmAt("2026-12-15T20:00:00Z")
    harness.coordinator.onDismissed(eightPm)

    restartAt("2026-12-16T00:30:00Z")
    unlockAt("2026-12-16T00:35:00Z")

    assertEquals(emptyList(), shade.shown)
    assertEquals(emptyList(), shownSinceTheUnlock())
    assertNextAlarm("2026-12-16T08:00:00Z")
  }

  @Test
  fun aReminderMissedWhileThePhoneWasOffDoesNotFireOnceItsDosesAreMissed() = runBlocking {
    addDaily("Examplin", LocalTime(8, 0), endDate = firstDay)
    addDaily("Examplin", LocalTime(9, 0), startDate = LocalDate(2026, 12, 16))

    restartAt("2026-12-16T11:03:00Z")

    val nineAmNextDay = LocalDateTime(2026, 12, 16, 9, 0)
    assertEquals(listOf(ShownBeforeUnlock(nineAmNextDay, doseCount = 1, alert = true)), shade.shown)
    assertNextAlarm("2026-12-16T11:13:00Z")
  }

  @Test
  fun aLateAlarmStillShowsYesterdaysReminder() = runBlocking {
    waitForTheAlarmAtAMinuteToMidnight()

    harness.clock.current = Instant.parse("2026-12-16T00:00:05Z")
    beforeUnlock.reschedule()

    assertEquals(ShownBeforeUnlock(minuteToMidnight, doseCount = 1, alert = true), shade.shown.last())
  }

  @Test
  fun aSwipeOfAnotherReminderBeforeALateAlarmShowsYesterdaysReminderInItsPlace() = runBlocking {
    waitForTheAlarmAtAMinuteToMidnight()

    harness.clock.current = Instant.parse("2026-12-16T00:00:05Z")
    beforeUnlock.swipeAway(tenToMidnight)

    assertEquals(setOf(minuteToMidnight), shade.showing)
    assertEquals(ShownBeforeUnlock(minuteToMidnight, doseCount = 1, alert = true), shade.shown.last())
    assertNextAlarm("2026-12-16T00:10:00Z")
  }

  @Test
  fun aClockChangeBeforeALateAlarmLeavesYesterdaysReminderToTheAlarm() = runBlocking {
    waitForTheAlarmAtAMinuteToMidnight()

    harness.clock.current = Instant.parse("2026-12-16T00:00:05Z")
    tellOf(Intent.ACTION_TIME_CHANGED)
    assertEquals(setOf(tenToMidnight), shade.showing)
    assertNextAlarm("2026-12-15T23:59:00Z")

    beforeUnlock.reschedule()
    assertEquals(setOf(tenToMidnight, minuteToMidnight), shade.showing)
  }

  @Test
  fun aReminderThatWasShowingComesBackSilentlyAndFiresIfItsRepeatPassed() = runBlocking {
    addDaily("Examplin", eightAm.time)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    restartAt("2026-12-15T08:05:00Z")
    assertEquals(listOf(ShownBeforeUnlock(eightAm, doseCount = 1, alert = false)), shade.shown)
    assertNextAlarm("2026-12-15T08:10:00Z")

    restartAt("2026-12-15T08:25:00Z")
    assertEquals(ShownBeforeUnlock(eightAm, doseCount = 1, alert = true), shade.shown.last())
    assertNextAlarm("2026-12-15T08:35:00Z")
  }

  @Test
  fun aSnoozedReminderWaitsForItsTimeAndIsStillCalledSnoozedAfterTheUnlock() = runBlocking {
    addDaily("Examplin", eightAm.time)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.coordinator.onSnooze(eightAm)

    restartAt("2026-12-15T08:05:00Z")
    assertEquals(emptyList(), shade.shown)
    ringAt("2026-12-15T08:30:00Z")
    unlockAt("2026-12-15T08:35:00Z")

    assertEquals(listOf(eightAm to false), shownSinceTheUnlock())
    assertEquals(true, harness.notifier.shown.last().snoozed)
    assertNextAlarm("2026-12-15T08:40:00Z")
  }

  @Test
  fun aSnoozedReminderComesBackWithinThirtyMinutesAfterTheClockGoesBack() = runBlocking {
    addDaily("Examplin", eightAm.time)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.clock.current = Instant.parse("2026-12-15T09:00:00Z")
    harness.coordinator.onSnooze(eightAm)
    restartAt("2026-12-15T09:05:00Z")
    assertNextAlarm("2026-12-15T09:30:00Z")

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    tellOf(Intent.ACTION_TIME_CHANGED)

    assertEquals(emptyList(), shade.shown)
    ringAt("2026-12-15T08:35:00Z")
    assertEquals(setOf(eightAm), shade.showing)
  }

  @Test
  fun aReminderPutAwayBeforeTheRestartStaysAway() = runBlocking {
    addDaily("Examplin", eightAm.time)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.coordinator.onDismissed(eightAm)

    restartAt("2026-12-15T08:05:00Z")

    assertEquals(emptyList(), shade.shown)
    assertNextAlarm("2026-12-16T08:00:00Z")
  }

  @Test
  fun aPhoneLockedPastTheEndOfTheListRemindsOfTodayAtTheUnlock() = runBlocking {
    addDaily("Examplin", eightAm.time)
    addDaily("Sampline", LocalTime(9, 0), startDate = LocalDate(2026, 12, 22), endDate = LocalDate(2026, 12, 22))
    val listed = list.read().reminders.filter { it.dueAt.date < LocalDate(2026, 12, 22) }
    list.write(ListedReminders(listed))
    (15..21).forEach { day -> restartAt("2026-12-${day}T08:00:00Z") }

    unlockAt("2026-12-22T10:00:00Z")

    val lastDay = LocalDate(2026, 12, 22)
    assertEquals(
      listOf(LocalDateTime(lastDay, LocalTime(8, 0)) to true, LocalDateTime(lastDay, LocalTime(9, 0)) to true),
      shownSinceTheUnlock(),
    )
  }

  @Test
  fun aReminderFollowsATimeZoneChangeAndAClockSetBack() = runBlocking {
    addDaily("Examplin", eightAm.time)
    restartAt("2026-12-15T07:30:00Z")

    zone = TimeZone.of("Europe/Berlin")
    tellOf(Intent.ACTION_TIMEZONE_CHANGED)
    assertEquals(setOf(eightAm), shade.showing)

    harness.clock.current = Instant.parse("2026-12-15T06:30:00Z")
    tellOf(Intent.ACTION_TIME_CHANGED)
    assertEquals(emptySet(), shade.showing)
    assertNextAlarm("2026-12-15T07:00:00Z")
  }

  @Test
  fun aRestartInWhichNothingChangedLeavesTheRemindersAsTheyWere() = runBlocking {
    addDaily("Examplin", eightAm.time)
    val (today, later) = list.read().reminders.partition { it.dueAt == eightAm }
    list.write(ListedReminders(today.map { it.copy(status = ListedStatus.StaysAway) } + later))
    harness.clock.current = Instant.parse("2026-12-15T08:00:00Z")
    val repeating = ActiveReminder(eightAm, ReminderPhase.Repeating(Instant.parse("2026-12-15T08:10:00Z")))
    harness.stateStore.writeAll(listOf(repeating))

    restartAt("2026-12-15T08:03:00Z")
    unlockAt("2026-12-15T08:05:00Z")

    assertEquals(repeating.phase, harness.stateStore.reminders.single().phase)
  }

  @Test
  fun theUnlockTakesTheListOverOnceAlsoWhenTheNewListCantBeSaved() = runBlocking {
    addDaily("Examplin", eightAm.time)
    restartAt("2026-12-15T07:56:00Z")
    ringAt("2026-12-15T08:00:00Z")
    list.isFull = true
    unlockAt("2026-12-15T08:05:00Z").onDismissed(eightAm)

    unlockAt("2026-12-15T08:20:00Z")

    assertEquals(emptyList(), shownSinceTheUnlock())
  }

  private suspend fun addDaily(
    name: String,
    time: LocalTime,
    startDate: LocalDate = firstDay,
    endDate: LocalDate? = null,
  ) = harness.addDailyMedication(name, "10 mg", time, "1", startDate, endDate)

  private suspend fun addDosesInTheMorningAndEvening() =
    harness.addScheduledMedication("Examplin", listOf(eightAm.time to "1", eightPm.time to "1"))

  private suspend fun waitForTheAlarmAtAMinuteToMidnight() {
    addDaily("Examplin", minuteToMidnight.time)
    addDaily("Sampline", tenToMidnight.time)
    list.write(list.read().withMissedTimesOn(LocalDate(2026, 12, 17)))
    restartAt("2026-12-15T23:45:00Z")
    ringAt("2026-12-15T23:50:00Z")
    assertNextAlarm("2026-12-15T23:59:00Z")
  }

  private suspend fun restartAt(isoInstant: String) {
    harness.clock.current = Instant.parse(isoInstant)
    harness.alarmGateway.scheduledAlarm = null
    harness.notifier.clearShade()
    shade.showing.clear()
    tellOf(Intent.ACTION_LOCKED_BOOT_COMPLETED)
  }

  private suspend fun tellOf(action: String) = assertTrue(dispatchSystemReminderEvent(action, beforeUnlock))

  private suspend fun ringAt(isoInstant: String) {
    assertNextAlarm(isoInstant)
    harness.clock.current = Instant.parse(isoInstant)
    beforeUnlock.reschedule()
  }

  private suspend fun unlockAt(isoInstant: String): ReminderCoordinator {
    isUnlocked = true
    harness.clock.current = Instant.parse(isoInstant)
    harness.notifier.shown.clear()
    return harness.coordinatorAfterRestart(beforeUnlock).also {
      it.rescheduleUnlessAlarmPassed()
      it.reschedule()
    }
  }

  private fun shownSinceTheUnlock(): List<Pair<LocalDateTime, Boolean>> =
    harness.notifier.shown.map { it.group.dueAt to it.alert }

  private fun assertNextAlarm(isoInstant: String) =
    assertEquals(Instant.parse(isoInstant), harness.alarmGateway.nextAlarm())
}

private fun FakeAlarmGateway.nextAlarm(): Instant =
  Instant.fromEpochMilliseconds(assertNotNull(scheduledAlarm).triggerAtMillis)

private fun ListedReminders.withMissedTimesOn(date: LocalDate): ListedReminders = copy(
  reminders = reminders.map { reminder ->
    reminder.copy(dosesMissedAt = reminder.dosesMissedAt.map { LocalDateTime(date, LocalTime(0, 0)) })
  },
)

private data class ShownBeforeUnlock(val dueAt: LocalDateTime, val doseCount: Int, val alert: Boolean)

private class FakeBeforeUnlockNotifier : BeforeUnlockNotifier {
  val shown = mutableListOf<ShownBeforeUnlock>()
  val showing = mutableSetOf<LocalDateTime>()

  override fun show(dueAt: LocalDateTime, doseCount: Int, alert: Boolean) {
    val isNew = showing.add(dueAt)
    if (alert || isNew) shown.add(ShownBeforeUnlock(dueAt, doseCount, alert))
  }

  override fun cancel(dueAt: LocalDateTime) {
    showing.remove(dueAt)
  }
}
