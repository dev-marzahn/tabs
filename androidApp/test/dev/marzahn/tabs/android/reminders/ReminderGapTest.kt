package dev.marzahn.tabs.android.reminders

import android.content.Intent
import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.time.Instant

class ReminderGapTest {
  private val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
  private val noon = LocalDateTime(2026, 12, 15, 12, 0)
  private val eightPm = LocalDateTime(2026, 12, 15, 20, 0)
  private val berlin = TimeZone.of("Europe/Berlin")
  private var zone: TimeZone = TimeZone.UTC

  private val opened: suspend TestHarness.() -> Unit = { coordinator.reschedule() }
  private val updated: suspend TestHarness.() -> Unit = {
    dispatchSystemReminderEvent(Intent.ACTION_MY_PACKAGE_REPLACED, coordinator)
  }
  private val phoneStarted: suspend TestHarness.() -> Unit = {
    dispatchSystemReminderEvent(Intent.ACTION_BOOT_COMPLETED, coordinator)
  }
  private val phoneStartedAndSetItsClockFirst: suspend TestHarness.() -> Unit = {
    dispatchSystemReminderEvent(Intent.ACTION_TIME_CHANGED, coordinator)
    phoneStarted()
  }

  @Test
  fun aReminderMissedInAGapFiresAtOnceWithSoundAndRepeatsFromThere() = afterEachGap { endGap ->
    endGapAt("2026-12-15T08:03:21Z", endGap)

    assertEquals(listOf(eightAm to true), posts())
    fireEveryTenMinutes(from = "2026-12-15T08:13:00Z", until = "2026-12-15T08:53:00Z")
    assertEquals(setOf(eightAm), notifier.showing())
  }

  @Test
  fun aReminderAnOlderVersionLeftSilentRepeatsAgainAfterTheUpdateAndASnoozedOneKeepsItsTime() =
    withDosesAtEightAndNoon {
      fireAlarmAt("2026-12-15T08:00:00Z")
      fireAlarmAt("2026-12-15T12:00:00Z")
      stateStore.reminders = keptByAnOlderVersion(
        """[{"dueAt":"2026-12-15T08:00","phase":{"type":"silent"},"shownDoseCount":1},""" +
          """{"dueAt":"2026-12-15T12:00","phase":{"type":"snoozed","wakeAt":"2026-12-15T12:18:00Z"},""" +
          """"isSnoozed":true}]""",
      )
      loseTheShade()

      endGapAt("2026-12-15T12:05:00Z", updated)

      assertEquals(listOf(eightAm to true), posts())
      assertEquals(Instant.parse("2026-12-15T12:15:00Z"), nextAlarm())
      fireAlarmAt("2026-12-15T12:15:00Z")
      fireAlarmAt("2026-12-15T12:18:00Z")
      assertEquals(listOf(eightAm to true, eightAm to true, noon to true), posts())
    }

  @Test
  fun aReminderAnOlderVersionLeftSilentGoesAfterTheUpdateOnceItsDosesAreMissed() = withDosesAtEightAndNoon {
    fireAlarmAt("2026-12-15T08:00:00Z")
    stateStore.reminders = keptByAnOlderVersion("""[{"dueAt":"2026-12-15T08:00","phase":{"type":"silent"}}]""")
    notifier.shown.clear()

    endGapAt("2026-12-16T07:00:00Z", updated)

    assertEquals(emptyList(), posts())
    assertEquals(emptySet(), notifier.showing())
    assertEquals(emptyList(), stateStore.reminders)
  }

  @Test
  fun aSwipeBeforeTheUpdateIsCaughtUpOnRepeatsTheReminderAnOlderVersionLeftSilent() = withDosesAtEightAndNoon {
    fireAlarmAt("2026-12-15T08:00:00Z")
    fireAlarmAt("2026-12-15T12:00:00Z")
    stateStore.reminders = keptByAnOlderVersion(
      """[{"dueAt":"2026-12-15T08:00","phase":{"type":"silent"},"shownDoseCount":1},""" +
        """{"dueAt":"2026-12-15T12:00","phase":{"type":"repeating","repeatsSent":0,""" +
        """"nextRepeatAt":"2026-12-15T12:10:00Z"},"shownDoseCount":1}]""",
    )
    loseTheShade()
    clock.current = Instant.parse("2026-12-15T12:05:00Z")

    coordinator.onDismissed(noon)

    assertEquals(listOf(eightAm to true), posts())
    fireEveryTenMinutes(from = "2026-12-15T12:15:00Z", until = "2026-12-15T12:35:00Z")
    assertEquals(setOf(eightAm), notifier.showing())
  }

  @Test
  fun aReminderMissedYesterdayDoesNotFire() = afterEachGap { endGap ->
    endGapAt("2026-12-16T07:00:00Z", endGap)

    assertEquals(emptyList(), posts())
  }

  @Test
  fun yesterdayEveningsReminderMissedInAGapFiresAtOnceAndRepeatsUntilTheMorningDose() =
    afterEachGap(::withDosesInTheMorningAndEvening) { endGap ->
      endGapAt("2026-12-16T00:30:00Z", endGap)

      assertEquals(listOf(eightPm to true), posts())
      fireEveryTenMinutes(from = "2026-12-16T00:40:00Z", until = "2026-12-16T07:50:00Z")
      fireAlarmAt("2026-12-16T08:00:00Z")
      assertEquals(setOf(LocalDateTime(2026, 12, 16, 8, 0)), notifier.showing())
    }

  @Test
  fun yesterdayEveningsReminderAnsweredOrSwipedAwayBeforeTheGapStaysAway() {
    val putAway = listOf<suspend TestHarness.() -> Unit>(
      { coordinator.onDismissed(eightPm) },
      { coordinator.onSkipAll(eightPm) },
    )
    for (putAwayEveningReminder in putAway) {
      afterEachGap(::withDosesInTheMorningAndEvening) { endGap ->
        fireAlarmAt("2026-12-15T20:00:00Z")
        putAwayEveningReminder()
        loseTheShade()

        endGapAt("2026-12-16T00:30:00Z", endGap)

        assertEquals(emptyList(), posts())
        assertEquals(Instant.parse("2026-12-16T08:00:00Z"), nextAlarm())
      }
    }
  }

  @Test
  fun aLateAlarmFromJustBeforeMidnightShowsItsReminderOnceWhateverRunsBeforeIt() {
    val nothing: suspend TestHarness.() -> Unit = {}
    val aSwipe: suspend TestHarness.() -> Unit = { coordinator.onDismissed(eightAm) }
    for (runFirst in listOf(nothing, aSwipe, opened)) {
      withDosesAt(LocalTime(8, 0), LocalTime(23, 59)) {
        fireAlarmAt("2026-12-15T08:00:00Z")
        coordinator.onDismissed(eightAm)
        notifier.shown.clear()

        endGapAt("2026-12-16T00:00:05Z", runFirst)
        coordinator.onAlarmFired()

        assertEquals(listOf(LocalDateTime(2026, 12, 15, 23, 59) to true), posts())
        assertEquals(Instant.parse("2026-12-16T00:10:00Z"), nextAlarm())
      }
    }
  }

  @Test
  fun aLateAlarmDoesNotBringBackItsReminderSwipedAwayBeforeItArrives() =
    withDosesAt(LocalTime(8, 0), LocalTime(23, 59)) {
      fireAlarmAt("2026-12-15T08:00:00Z")
      coordinator.onDismissed(eightAm)
      notifier.shown.clear()
      val lastMinute = LocalDateTime(2026, 12, 15, 23, 59)
      endGapAt("2026-12-16T00:00:05Z", opened)
      coordinator.onDismissed(lastMinute)

      coordinator.onAlarmFired()

      assertEquals(listOf(lastMinute to true), posts())
      assertEquals(emptySet(), notifier.showing())
      assertEquals(Instant.parse("2026-12-16T08:00:00Z"), nextAlarm())
    }

  @Test
  fun aReminderThatWasShowingComesBackSilentlyAndKeepsItsRepeatTimes() = afterEachGap { endGap ->
    fireAlarmAt("2026-12-15T08:00:00Z")
    loseTheShade()

    endGapAt("2026-12-15T08:07:00Z", endGap)

    assertEquals(listOf(eightAm to false), posts())
    assertEquals(Instant.parse("2026-12-15T08:10:00Z"), nextAlarm())
  }

  @Test
  fun aRepeatWhoseTimePassedFiresAtOnceAndTheNextOnesFollowFromThere() = afterEachGap { endGap ->
    fireAlarmAt("2026-12-15T08:00:00Z")
    loseTheShade()

    endGapAt("2026-12-15T08:25:00Z", endGap)

    assertEquals(listOf(eightAm to true), posts())
    fireEveryTenMinutes(from = "2026-12-15T08:35:00Z", until = "2026-12-15T09:15:00Z")
  }

  @Test
  fun aSnoozedReminderStaysAwayUntilItsTime() = afterEachGap { endGap ->
    snoozeAtThreePastEight()

    endGapAt("2026-12-15T08:10:00Z", endGap)

    assertEquals(emptyList(), posts())
    assertEquals(Instant.parse("2026-12-15T08:33:00Z"), nextAlarm())
  }

  @Test
  fun aSnoozedReminderWhoseTimePassedFiresAtOnceAndRepeatsFromThere() = afterEachGap { endGap ->
    snoozeAtThreePastEight()

    endGapAt("2026-12-15T09:00:00Z", endGap)

    assertEquals(listOf(eightAm to true), posts())
    fireEveryTenMinutes(from = "2026-12-15T09:10:00Z", until = "2026-12-15T09:50:00Z")
  }

  @Test
  fun aReminderSwipedAwayBeforeTheGapStaysAwayAlsoWhenALaterOneWasMissed() = afterEachGap { endGap ->
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onDismissed(eightAm)
    loseTheShade()

    endGapAt("2026-12-15T09:00:00Z", endGap)
    assertEquals(emptyList(), posts())

    endGapAt("2026-12-15T13:00:00Z", endGap)
    assertEquals(listOf(noon to true), posts())
  }

  @Test
  fun anAnsweredReminderStaysAway() = afterEachGap { endGap ->
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onTakeAll(eightAm)
    loseTheShade()

    endGapAt("2026-12-15T09:00:00Z", endGap)

    assertEquals(emptyList(), posts())
  }

  @Test
  fun anAlarmThatStartsTabsShowsItsReminderOnceAndKeepsItsRepeats() = withDosesAtEightAndNoon {
    clock.current = Instant.parse("2026-12-15T08:00:00.300Z")

    coordinator.rescheduleUnlessAlarmPassed()
    coordinator.onAlarmFired()

    assertEquals(listOf(eightAm to true), posts())
    fireEveryTenMinutes(from = "2026-12-15T08:10:00Z", until = "2026-12-15T08:50:00Z")
  }

  @Test
  fun anEditBeforeALateAlarmArrivesShowsItsReminderOnceWithRepeats() = withDosesAtEightAndNoon {
    clock.current = Instant.parse("2026-12-15T08:05:00Z")

    coordinator.reschedule()
    coordinator.onAlarmFired()

    assertEquals(listOf(eightAm to true), posts())
    assertEquals(Instant.parse("2026-12-15T08:15:00Z"), nextAlarm())
  }

  @Test
  fun aReminderWhoseAlarmCouldNotBeSetIsCaughtUpOn() = withDosesAtEightAndNoon {
    fireAlarmAt("2026-12-15T08:00:00Z")
    alarmGateway.isRefusing = true
    assertFailsWith<IllegalStateException> { coordinator.onDismissed(eightAm) }
    alarmGateway.isRefusing = false
    loseTheShade()

    endGapAt("2026-12-15T12:05:00Z", opened)

    assertEquals(listOf(noon to true), posts())
  }

  @Test
  fun aReminderWhoseMinutePassedOnlyOnANewTimeZonesClockFiresAtOnceAndRepeats() = afterEachGap { endGap ->
    zone = berlin
    endGapAt("2026-12-15T07:30:00Z", endGap)

    assertEquals(listOf(eightAm to true), posts())
    assertEquals(Instant.parse("2026-12-15T07:40:00Z"), nextAlarm())
  }

  @Test
  fun aTimeZoneChangeWhileTabsRunsFiresTheReminderItSkippedAndRepeatsIt() = withDosesAtEightAndNoon {
    clock.current = Instant.parse("2026-12-15T07:30:00Z")
    zone = berlin

    dispatchSystemReminderEvent(Intent.ACTION_TIMEZONE_CHANGED, coordinator)

    assertEquals(listOf(eightAm to true), posts())
    assertEquals(Instant.parse("2026-12-15T07:40:00Z"), nextAlarm())
  }

  @Test
  fun aReminderMissedOnBothClocksFiresOnceAndRepeats() = afterEachGap { endGap ->
    zone = berlin
    endGapAt("2026-12-15T08:20:00Z", endGap)

    assertEquals(listOf(eightAm to true), posts())
    assertEquals(Instant.parse("2026-12-15T08:30:00Z"), nextAlarm())
  }

  @Test
  fun aReminderSwipedAwayStaysAwayWhenANewTimeZonesClockSkipsALaterOne() = afterEachGap { endGap ->
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onDismissed(eightAm)
    loseTheShade()

    zone = berlin
    endGapAt("2026-12-15T11:30:00Z", endGap)

    assertEquals(listOf(noon to true), posts())
  }

  @Test
  fun aLateAlarmAfterATimeZoneChangeStillShowsItsReminder() = withDosesAtEightAndNoon {
    zone = berlin

    fireAlarmAt("2026-12-15T08:00:00Z")

    assertEquals(listOf(eightAm to true), posts())
    assertEquals(Instant.parse("2026-12-15T08:10:00Z"), nextAlarm())
  }

  @Test
  fun swipingAReminderAwayBeforeALateAlarmArrivesShowsTheLaterReminderWithRepeats() = withDosesAtEightAndNoon {
    leaveShowingUntilTheNoonAlarmIsLate()

    coordinator.onDismissed(eightAm)

    assertEquals(listOf(noon to true), posts())
    assertEquals(setOf(noon), notifier.showing())
    assertEquals(Instant.parse("2026-12-15T12:12:00Z"), nextAlarm())
  }

  @Test
  fun snoozingAReminderBeforeALateAlarmArrivesShowsTheLaterReminderWithRepeats() = withDosesAtEightAndNoon {
    leaveShowingUntilTheNoonAlarmIsLate()

    coordinator.onSnooze(eightAm)

    assertEquals(listOf(noon to true), posts())
    assertEquals(setOf(noon), notifier.showing())
    assertEquals(Instant.parse("2026-12-15T12:12:00Z"), nextAlarm())
    fireEveryTenMinutes(from = "2026-12-15T12:12:00Z", until = "2026-12-15T12:22:00Z")
    fireAlarmAt("2026-12-15T12:32:00Z")
    assertEquals(setOf(eightAm, noon), notifier.showing())
  }

  private fun afterEachGap(
    withDoses: (suspend TestHarness.() -> Unit) -> Unit = ::withDosesAtEightAndNoon,
    block: suspend TestHarness.(endGap: suspend TestHarness.() -> Unit) -> Unit,
  ) {
    for (endGap in listOf(opened, updated, phoneStarted, phoneStartedAndSetItsClockFirst)) {
      withDoses { block(endGap) }
    }
  }

  private fun withDosesAtEightAndNoon(block: suspend TestHarness.() -> Unit) = withHarness {
    val onlyToday = LocalDate(2026, 12, 15)
    addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1", endDate = onlyToday)
    addDailyMedication("Sampline", "5 mg", LocalTime(12, 0), "1", endDate = onlyToday)
    block()
  }

  private fun withDosesInTheMorningAndEvening(block: suspend TestHarness.() -> Unit) =
    withDosesAt(LocalTime(8, 0), LocalTime(20, 0), block = block)

  private fun withDosesAt(vararg times: LocalTime, block: suspend TestHarness.() -> Unit) = withHarness {
    addScheduledMedication("Examplin", times.map { it to "1" })
    block()
  }

  private fun withHarness(block: suspend TestHarness.() -> Unit) = runBlocking {
    zone = TimeZone.UTC
    ReminderCoordinatorTest.createHarness(
      initialNow = Instant.parse("2026-12-15T06:00:00Z"),
      zoneProvider = TimeZoneProvider { zone },
    ).block()
  }

  private suspend fun TestHarness.endGapAt(isoInstant: String, endGap: suspend TestHarness.() -> Unit) {
    clock.current = Instant.parse(isoInstant)
    coordinator.rescheduleUnlessAlarmPassed()
    endGap()
  }

  private suspend fun TestHarness.snoozeAtThreePastEight() {
    fireAlarmAt("2026-12-15T08:00:00Z")
    clock.current = Instant.parse("2026-12-15T08:03:00Z")
    coordinator.onSnooze(eightAm)
    loseTheShade()
  }

  private fun keptByAnOlderVersion(raw: String): List<ActiveReminder> =
    SharedPreferencesReminderStateStore(
      storage = InMemoryReminderStateStorage(raw = raw),
      onCorruptState = { error("Unreadable") },
    ).readAll()

  private suspend fun TestHarness.leaveShowingUntilTheNoonAlarmIsLate() {
    fireEveryTenMinutes(from = "2026-12-15T08:00:00Z", until = "2026-12-15T11:50:00Z")
    notifier.shown.clear()
    clock.current = Instant.parse("2026-12-15T12:02:00Z")
  }

  private fun TestHarness.loseTheShade() {
    notifier.clearShade()
    notifier.shown.clear()
  }

  private fun TestHarness.posts(): List<Pair<LocalDateTime, Boolean>> =
    notifier.shown.map { it.group.dueAt to it.alert }

  private fun TestHarness.nextAlarm(): Instant =
    Instant.fromEpochMilliseconds(assertNotNull(alarmGateway.scheduledAlarm).triggerAtMillis)
}
