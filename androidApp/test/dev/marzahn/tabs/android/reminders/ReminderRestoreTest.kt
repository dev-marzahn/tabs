package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.database.BasedOnRestore
import dev.marzahn.tabs.logic.database.ReplacedDataException
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.reminders.tryReschedule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderRestoreTest {
  private val eightAm = LocalDateTime(2026, 12, 15, 8, 0)
  private val nineAm = LocalDateTime(2026, 12, 15, 9, 0)
  private val eightPm = LocalDateTime(2026, 12, 15, 20, 0)

  @Test
  fun aRestoreEndsEveryEarlierReminderAndRemindsFromThereOfADoseStillDueToday() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    clock.current = Instant.parse("2026-12-15T08:02:00Z")
    coordinator.onSnooze(eightAm)
    val unlisted = notifier.shown.single().group.copy(dueAt = nineAm)
    notifier.show(unlisted, snoozed = false, alert = true)
    notifier.shown.clear()

    assertTrue(coordinator.resetAfter {})

    assertEquals(setOf(eightAm), notifier.showing())
    val reminder = notifier.shown.single()
    assertEquals(listOf(true, false), listOf(reminder.alert, reminder.snoozed))
    fireEveryTenMinutes(from = "2026-12-15T08:12:00Z", until = "2026-12-15T08:52:00Z")
  }

  @Test
  fun aDosePassedBeforeADeviceRestoreSetTheRemindersNeverHasOneAndALaterOneHas() = withDoseAtEight {
    addDailyMedication("Sampline", "5 mg", LocalTime(9, 0), "1")
    clock.current = Instant.parse("2026-12-15T08:05:00Z")
    alarmGateway.isRefusing = true
    assertFalse(coordinator.resetAfter(PassedDoses.NeverRemindedOf) {})
    clock.current = Instant.parse("2026-12-15T08:30:00Z")
    alarmGateway.isRefusing = false

    coordinator.reschedule()

    assertEquals(emptySet(), notifier.showing())
    assertEquals(Instant.parse("2026-12-15T09:00:00Z"), nextAlarm())

    clock.current = Instant.parse("2026-12-15T09:10:00Z")
    coordinator.reschedule()
    assertEquals(setOf(nineAm), notifier.showing())
  }

  @Test
  fun aBackupFilesRestoreRemindsOnceMoreOfADoseSwipedAwayBeforeItButNotOfOneSwipedAwaySince() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onDismissed(eightAm)
    notifier.shown.clear()

    clock.current = Instant.parse("2026-12-15T08:05:00Z")
    coordinator.resetAfter {}
    assertEquals(eightAm, notifier.shown.single().group.dueAt)

    coordinator.onAction(shownNow(eightAm), ReminderAction.Dismiss)
    coordinator.reschedule()
    assertEquals(emptySet(), notifier.showing())
  }

  @Test
  fun aBackupFilesRestoreRemindsOfYesterdayEveningsDoseStillDueAlsoWhenItWasSwipedAwayBeforeIt() {
    for (isSwipedAway in listOf(false, true)) {
      withDosesInTheMorningAndEvening {
        fireAlarmAt("2026-12-15T20:00:00Z")
        if (isSwipedAway) coordinator.onDismissed(eightPm)
        notifier.shown.clear()

        clock.current = Instant.parse("2026-12-16T00:30:00Z")
        assertTrue(coordinator.resetAfter {})

        val reminder = notifier.shown.single()
        assertEquals(eightPm to true, reminder.group.dueAt to reminder.alert)
        fireEveryTenMinutes(from = "2026-12-16T00:40:00Z", until = "2026-12-16T07:50:00Z")
      }
    }
  }

  @Test
  fun yesterdayEveningsDoseFromBeforeADeviceRestoreSetTheRemindersNeverHasOne() = withDosesInTheMorningAndEvening {
    clock.current = Instant.parse("2026-12-16T00:30:00Z")
    assertTrue(coordinator.resetAfter(PassedDoses.NeverRemindedOf) {})

    clock.current = Instant.parse("2026-12-16T01:00:00Z")
    coordinator.reschedule()

    assertEquals(emptyList(), notifier.shown)
    assertEquals(Instant.parse("2026-12-16T08:00:00Z"), nextAlarm())
  }

  @Test
  fun aStartAfterARestoreCutOffEndsItsResetAlsoWhenAnAlarmPassedMeanwhile() = withDoseAtEight {
    stopDuringARestore()
    clock.current = Instant.parse("2026-12-15T09:00:00Z")

    coordinator.rescheduleUnlessAlarmPassed()

    assertNull(stateStore.readMark().resetStep)
    assertEquals(Instant.parse("2026-12-15T09:10:00Z"), nextAlarm())
    coordinator.reschedule()
    assertEquals(eightAm, notifier.shown.single().group.dueAt)
  }

  @Test
  fun anActionTappedDuringARestoreRecordsNothingInTheRestoredData() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:30Z")

    duringARestore(
      arriving = {
        coordinator.onTakeAll(eightAm)
        coordinator.onDismissed(eightAm)
      },
    )

    assertEquals(emptyList(), intakeRepository.getAll())
    assertTrue(notifier.isShowing(eightAm))
  }

  @Test
  fun anActionTappedDuringARestoreThatFailsIsRecorded() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")

    duringARestore(arriving = { coordinator.onTakeAll(eightAm) }, thenFails = true)

    assertIs<Intake.Taken>(intakeRepository.getAll().single())
    assertFalse(notifier.isShowing(eightAm))
  }

  @Test
  fun aSnoozeTappedOnAScreenDuringARestoreLeavesTheRestoredReminderShowing() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    val oldDataOnScreen = BasedOnRestore(coordinator.lastRestoreId)

    duringARestore(
      arriving = {
        assertFailsWith<ReplacedDataException> { withContext(oldDataOnScreen) { coordinator.snooze(eightAm) } }
        assertNull(coordinator.restoreWithUnsetReminders.value)
      },
    )

    assertTrue(notifier.isShowing(eightAm))
  }

  @Test
  fun workHeldBackByARestoreSeesItsIdUnlessItFails() {
    for (fails in listOf(true, false)) {
      withDoseAtEight {
        val idBefore = coordinator.lastRestoreId
        var idSeen: Int? = null

        duringARestore(arriving = { coordinator.restoreGate.whileNoneRuns { idSeen = it } }, thenFails = fails)

        assertEquals(coordinator.lastRestoreId, idSeen)
        assertEquals(fails, idSeen == idBefore)
      }
    }
  }

  @Test
  fun aRestoreCutOffClearsTheOldNotificationsBeforeWorkThatNeedsNoneRunning() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onDismissed(eightAm)
    notifier.show(notifier.shown.first().group.copy(dueAt = nineAm), snoozed = false, alert = true)
    stopDuringARestore()

    coordinator.restoreGate.whileNoneRuns { assertFalse(notifier.isShowing(nineAm)) }
  }

  @Test
  fun anAlarmDuringARestoreShowsItsReminderOnceWhetherOrNotTheRestoreFails() {
    for (fails in listOf(true, false)) {
      withDoseAtEight {
        duringARestore(arriving = { fireAlarmAt("2026-12-15T08:00:20Z") }, thenFails = fails)

        assertEquals(eightAm, notifier.shown.single().group.dueAt)
      }
    }
  }

  @Test
  fun aFailedRestoreKeepsASnoozedReminder() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    coordinator.onSnooze(eightAm)
    val snoozed = stateStore.reminders

    assertFailsWith<IllegalStateException> { coordinator.resetAfter { error("Nothing replaced") } }
    coordinator.reschedule()

    assertEquals(snoozed, stateStore.reminders)
    assertEquals(Instant.parse("2026-12-15T08:30:00Z"), nextAlarm())
    assertFalse(notifier.isShowing(eightAm))
  }

  @Test
  fun anAnswerBeingHandledIsSavedBeforeTheDataIsReplaced() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    val gate = CompletableDeferred<Unit>()
    intakeDao.insertGate = gate
    var intakesWhenReplaced = 0

    coroutineScope {
      launch { coordinator.onTakeAll(eightAm) }
      yield()
      launch { coordinator.resetAfter { intakesWhenReplaced = intakeRepository.getAll().size } }
      yield()
      gate.complete(Unit)
    }

    assertEquals(1, intakesWhenReplaced)
  }

  @Test
  fun theFirstActionAfterACutOffRestoreIsDiscardedAndItsReminderShowsAgain() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    stopDuringARestore()
    notifier.shown.clear()
    clock.current = Instant.parse("2026-12-15T08:05:00Z")

    coordinator.onTakeAll(eightAm)

    assertEquals(emptyList(), intakeRepository.getAll())
    assertEquals(eightAm, notifier.shown.single().group.dueAt)
    assertNull(coordinator.restoreWithUnsetReminders.value)

    coordinator.onAction(shownNow(eightAm), ReminderAction.TakeAll)
    assertIs<Intake.Taken>(intakeRepository.getAll().single())
  }

  @Test
  fun anActionFromBeforeACutOffRestoreIsDiscardedAlsoWhenTheResetRanFirst() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    stopDuringARestore()

    coordinator.reschedule()
    coordinator.onSkipAll(eightAm)

    assertEquals(emptyList(), intakeRepository.getAll())
  }

  @Test
  fun refreshingTheRemindersShowingAfterACutOffRestoreEndsItsResetAndSetsTheAlarm() = withDoseAtEight {
    stopDuringARestore()
    alarmGateway.scheduledAlarm = null

    coordinator.shownReminders.refresh()

    assertNull(stateStore.readMark().resetStep)
    assertEquals(Instant.parse("2026-12-15T08:00:00Z"), nextAlarm())
  }

  @Test
  fun unsetRemindersAreToldAtEachStartUntilTheyAreSet() = withDoseAtEight {
    stopDuringARestore()
    alarmGateway.isRefusing = true
    assertNull(coordinator.restoreWithUnsetReminders.value)

    repeat(2) { assertFalse(coordinator.tryReschedule()) }
    assertEquals(stateStore.readMark().restoreId, coordinator.restoreWithUnsetReminders.value)

    alarmGateway.isRefusing = false
    assertTrue(coordinator.tryReschedule())
    assertNull(coordinator.restoreWithUnsetReminders.value)
    assertEquals(Instant.parse("2026-12-15T08:00:00Z"), nextAlarm())
  }

  @Test
  fun aReminderShownSinceTheRestoreStaysAndItsAnswerIsRecordedWhileRemindersAreUnset() = withDoseAtEight {
    addDailyMedication("Sampline", "5 mg", LocalTime(9, 0), "1")
    clock.current = Instant.parse("2026-12-15T08:05:00Z")
    alarmGateway.isRefusing = true
    assertFalse(coordinator.resetAfter {})
    assertFalse(coordinator.tryReschedule())
    assertEquals(eightAm, notifier.shown.single().group.dueAt)

    assertFailsWith<IllegalStateException> { coordinator.onAction(shownNow(eightAm), ReminderAction.TakeAll) }
    assertIs<Intake.Taken>(intakeRepository.getAll().single())

    clock.current = Instant.parse("2026-12-15T09:05:00Z")
    assertFalse(coordinator.tryReschedule())
    assertEquals(setOf(nineAm), notifier.showing())

    assertFailsWith<IllegalStateException> { coordinator.onAction(shownNow(nineAm), ReminderAction.Dismiss) }
    alarmGateway.isRefusing = false
    assertTrue(coordinator.tryReschedule())
    assertEquals(emptySet(), notifier.showing())
  }

  @Test
  fun aRestoreThatCantSaveItsMarkReplacesNothing() = withDoseAtEight {
    stateStore.isFull = true
    var replaced = false

    assertFailsWith<IllegalStateException> { coordinator.resetAfter { replaced = true } }

    assertFalse(replaced)
    assertEquals(RestoreMark(), stateStore.readMark())
  }

  @Test
  fun aFailedRestoreKeepsWhatAnEarlierOneLeftToDo() = withDoseAtEight {
    alarmGateway.isRefusing = true
    assertFalse(coordinator.resetAfter {})
    val left = stateStore.readMark()

    assertFailsWith<IllegalStateException> { coordinator.resetAfter { error("Nothing replaced") } }

    assertNotNull(left.resetStep)
    assertEquals(left, stateStore.readMark())
    assertEquals(left.restoreId, coordinator.restoreWithUnsetReminders.value)
  }

  private fun withDoseAtEight(block: suspend TestHarness.() -> Unit) = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.block()
  }

  private fun withDosesInTheMorningAndEvening(block: suspend TestHarness.() -> Unit) = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addScheduledMedication("Examplin", listOf(eightAm.time to "1", eightPm.time to "1"))
    harness.block()
  }

  private suspend fun TestHarness.duringARestore(
    arriving: suspend () -> Unit,
    thenFails: Boolean = false,
  ) = coroutineScope {
    val replacing = CompletableDeferred<Unit>()
    val restore = launch {
      val result = runCatching {
        coordinator.resetAfter {
          replacing.await()
          check(!thenFails) { "Nothing replaced" }
        }
      }
      assertEquals(thenFails, result.isFailure)
    }
    yield()
    val held = launch { arriving() }
    yield()
    assertFalse(held.isCompleted)
    replacing.complete(Unit)
    joinAll(restore, held)
  }

  private suspend fun TestHarness.stopDuringARestore() {
    var markOnDisk = RestoreMark()
    assertFailsWith<IllegalStateException> {
      coordinator.resetAfter {
        markOnDisk = stateStore.readMark()
        error("Stopped")
      }
    }
    stateStore.writeMark(markOnDisk)
  }

  private fun TestHarness.shownNow(dueAt: LocalDateTime) = ShownReminder(dueAt, stateStore.readMark().restoreId)

  private fun TestHarness.nextAlarm(): Instant =
    Instant.fromEpochMilliseconds(assertNotNull(alarmGateway.scheduledAlarm).triggerAtMillis)
}
