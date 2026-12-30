package dev.marzahn.tabs.android.reminders

import android.content.Intent
import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Instant

class ReminderListTest {
  private val directory = Files.createTempDirectory("list").toFile()
  private val failures = mutableListOf<String>()
  private val list = FileReminderList(directory, onFailure = failures::add)
  private var zone: TimeZone = TimeZone.UTC
  private val harness = ReminderCoordinatorTest.createHarness(
    initialNow = Instant.parse("2026-12-15T06:00:00Z"),
    zoneProvider = TimeZoneProvider { zone },
    areNamesShown = { true },
    reminderList = list,
  )
  private val firstDay = LocalDate(2026, 12, 15)
  private val eightAm = LocalDateTime(firstDay, LocalTime(8, 0))
  private val noon = LocalDateTime(firstDay, LocalTime(12, 0))

  @AfterTest
  fun deleteList() {
    directory.deleteRecursively()
  }

  @Test
  fun theFileHoldsTimesCountsAndStatusesAndNothingAboutTheMedicationsAlsoWithNamesOn() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    addOnFirstDay("Sampline", eightAm.time)
    addOnFirstDay("Examplin", noon.time)

    fireAlarmAt("2026-12-15T08:00:00Z")

    assertEquals(
      """{"reminders":[{"dueAt":"2026-12-15T08:00","dosesMissedAt":["2026-12-16T00:00","2026-12-16T00:00"],""" +
        """"status":{"type":"shown","nextRepeatAt":"2026-12-15T08:10:00Z"}},""" +
        """{"dueAt":"2026-12-15T12:00","dosesMissedAt":["2026-12-16T00:00"],"status":{"type":"notShownYet"}}],""" +
        """"nextAlarm":"2026-12-15T08:10:00Z"}""",
      directory.listFiles().orEmpty().single().readText(),
    )
  }

  @Test
  fun itHoldsTheNextSevenDaysAndEarlierRemindersStillDue() = withList {
    addDailyMedication("Examplin", "10 mg", eightAm.time, "1")
    clock.current = Instant.parse("2026-12-15T12:00:00Z")
    coordinator.catchUpAfterGap()

    val expectedDays = (15..22).map { day -> LocalDateTime(LocalDate(2026, 12, day), eightAm.time) }
    assertEquals(expectedDays, list.read().reminders.map { it.dueAt })
  }

  @Test
  fun itHoldsTheNextReminderHoweverFarOff() = withList {
    addDailyMedication("Examplin", "10 mg", eightAm.time, "1", startDate = LocalDate(2027, 3, 1))

    assertEquals(
      listOf(LocalDateTime(2027, 3, 1, 8, 0) to ListedStatus.NotShownYet),
      list.read().reminders.map { it.dueAt to it.status },
    )
  }

  @Test
  fun itFollowsAReminderThroughItsRepeatsASnoozeAndASwipe() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    assertEquals(ListedStatus.NotShownYet, statusOfEightAm())

    fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(ListedStatus.Shown(Instant.parse("2026-12-15T08:10:00Z")), statusOfEightAm())
    fireAlarmAt("2026-12-15T08:10:00Z")
    assertEquals(ListedStatus.Shown(Instant.parse("2026-12-15T08:20:00Z")), statusOfEightAm())
    coordinator.onSnooze(eightAm)
    assertEquals(ListedStatus.Snoozed(Instant.parse("2026-12-15T08:25:00Z")), statusOfEightAm())
    fireEveryTenMinutes(from = "2026-12-15T08:25:00Z", until = "2026-12-15T09:15:00Z")
    assertEquals(ListedStatus.Shown(Instant.parse("2026-12-15T09:25:00Z")), statusOfEightAm())

    coordinator.onDismissed(eightAm)
    assertEquals(ListedStatus.StaysAway, statusOfEightAm())
  }

  @Test
  fun anAnsweredReminderLeavesIt() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    addOnFirstDay("Sampline", noon.time)
    fireAlarmAt("2026-12-15T08:00:00Z")

    coordinator.onTakeAll(eightAm)

    assertEquals(listOf(noon), list.read().reminders.map { it.dueAt })
  }

  @Test
  fun itFollowsEachChangeToMedicationsAndSchedules() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    addOnFirstDay("Sampline", eightAm.time)
    assertEquals(listOf(eightAm to 2), dueTimesWithCounts())

    val (examplin, sampline) = scheduleRepository.getAll()
    scheduleRepository.edit(
      scheduleId = examplin.id,
      times = listOf(ScheduleTime(noon.time, Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = firstDay,
      endDate = firstDay,
    )
    assertEquals(listOf(eightAm to 1, noon to 1), dueTimesWithCounts())

    medicationRepository.archive(sampline.medicationId)
    assertEquals(listOf(noon to 1), dueTimesWithCounts())

    medicationRepository.delete(examplin.medicationId)
    assertEquals(emptyList(), dueTimesWithCounts())
  }

  @Test
  fun aRestoreReplacesWhatItSaidOfTheOldData() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onSnooze(eightAm)
    clock.current = Instant.parse("2026-12-15T08:02:00Z")

    coordinator.resetAfter {}

    assertEquals(ListedStatus.Shown(Instant.parse("2026-12-15T08:12:00Z")), statusOfEightAm())
  }

  @Test
  fun aNewTimeZoneOrAnEarlierClockChangesItAtOnce() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    clock.current = Instant.parse("2026-12-15T07:30:00Z")
    zone = TimeZone.of("Europe/Berlin")
    dispatchSystemReminderEvent(Intent.ACTION_TIMEZONE_CHANGED, coordinator)
    assertEquals(ListedStatus.Shown(Instant.parse("2026-12-15T07:40:00Z")), statusOfEightAm())

    clock.current = Instant.parse("2026-12-15T06:30:00Z")
    dispatchSystemReminderEvent(Intent.ACTION_TIME_CHANGED, coordinator)
    assertEquals(ListedStatus.NotShownYet, statusOfEightAm())
  }

  @Test
  fun anUpdateOrTheNextStartPutsAMissingOrOutdatedListRight() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    val current = list.read()

    directory.listFiles().orEmpty().single().delete()
    dispatchSystemReminderEvent(Intent.ACTION_MY_PACKAGE_REPLACED, coordinator)
    assertEquals(current, list.read())

    list.write(ListedReminders(current.reminders.map { it.copy(status = ListedStatus.StaysAway) }))
    coordinator.rescheduleUnlessAlarmPassed()
    assertEquals(current, list.read())
  }

  @Test
  fun aListThatCantBeSavedOrReadStopsNoReminder() = withList {
    addOnFirstDay("Examplin", eightAm.time)
    directory.listFiles().orEmpty().single().writeText("[{")
    assertEquals(emptyList(), list.read().reminders)
    directory.deleteRecursively()

    fireAlarmAt("2026-12-15T08:00:00Z")

    assertEquals(setOf(eightAm), notifier.showing())
    assertEquals(
      Instant.parse("2026-12-15T08:10:00Z").toEpochMilliseconds(),
      assertNotNull(alarmGateway.scheduledAlarm).triggerAtMillis,
    )
    assertEquals(listOf("The reminder list could not be read", "The reminder list could not be saved"), failures)
  }

  @Test
  fun leavingTheScreenWhileItsChangeWaitsForOtherReminderWorkStillUpdatesIt() = runBlocking {
    val slowList = SlowReminderList()
    val slow = ReminderCoordinatorTest.createHarness(harness.clock.current, reminderList = slowList)
    val saving = slowList.holdSaving()
    val otherWork = launch { slow.coordinator.reschedule() }
    yield()

    val change = launch { slow.addOnFirstDay("Examplin", eightAm.time) }
    yield()
    change.cancel()
    saving.complete(Unit)
    joinAll(otherWork, change)

    assertEquals(listOf(eightAm), slowList.read().reminders.map { it.dueAt })
  }

  @Test
  fun leavingTheScreenThatTriesTheRemindersAgainStillUpdatesIt() = runBlocking {
    val slowList = SlowReminderList()
    val slow = ReminderCoordinatorTest.createHarness(harness.clock.current, reminderList = slowList)
    slow.addOnFirstDay("Examplin", eightAm.time)
    slowList.write(ListedReminders())
    val saving = slowList.holdSaving()

    val retry = launch { slow.coordinator.reschedule() }
    yield()
    retry.cancel()
    saving.complete(Unit)
    retry.join()

    assertEquals(listOf(eightAm), slowList.read().reminders.map { it.dueAt })
  }

  private class SlowReminderList(private val saved: ReminderList = InMemoryReminderList()) : ReminderList by saved {
    private var saving = CompletableDeferred(Unit)

    fun holdSaving() = CompletableDeferred<Unit>().also { saving = it }

    override suspend fun write(listed: ListedReminders) {
      saving.await()
      saved.write(listed)
    }
  }

  private fun withList(block: suspend TestHarness.() -> Unit) = runBlocking { harness.block() }

  private suspend fun TestHarness.addOnFirstDay(name: String, time: LocalTime) =
    addDailyMedication(name, "10 mg", time, "1", endDate = firstDay)

  private suspend fun statusOfEightAm(): ListedStatus = list.read().reminders.single { it.dueAt == eightAm }.status

  private suspend fun dueTimesWithCounts(): List<Pair<LocalDateTime, Int>> =
    list.read().reminders.map { it.dueAt to it.dosesMissedAt.size }
}
