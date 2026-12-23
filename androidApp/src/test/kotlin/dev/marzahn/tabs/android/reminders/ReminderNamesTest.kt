package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderNamesTest {
  private val directory = Files.createTempDirectory("names").toFile()
  private val shownReminders = lazy { harness.coordinator.shownReminders }
  private var names: ReminderNames = FileReminderNames(directory, shownReminders)
  private val harness = ReminderCoordinatorTest.createHarness(
    initialNow = Instant.parse("2026-12-15T07:50:00Z"),
    areNamesShown = { names.areShown.value },
  )
  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val examplinAtEight = "Due 08:00 \u00b7 Examplin 10 mg, 1 tablet"

  @AfterTest
  fun deleteChoice() {
    directory.setReadable(true)
    directory.deleteRecursively()
  }

  @Test
  fun theChoiceChangesEveryReminderShowingWithoutSoundAndMovesNoAlarm() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    addExamplinAt(LocalTime(8, 5))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.fireAlarmAt("2026-12-15T08:05:00Z")
    val alarm = harness.alarmGateway.scheduledAlarm
    val reminders = harness.stateStore.reminders.toList()
    assertEquals(listOf<String?>(null, null), harness.notifier.namesShowing())

    assertTrue(names.setShown(true))
    assertEquals(
      listOf<String?>(examplinAtEight, "Due 08:05 \u00b7 Examplin 10 mg, 1 tablet"),
      harness.notifier.namesShowing(),
    )

    assertTrue(names.setShown(false))
    assertEquals(listOf<String?>(null, null), harness.notifier.namesShowing())
    assertTrue(harness.notifier.shown.drop(2).none { it.alert })
    assertEquals(alarm, harness.alarmGateway.scheduledAlarm)
    assertEquals(reminders, harness.stateStore.reminders)
  }

  @Test
  fun theChoiceKeepsAnAlarmAndroidDeliversLate() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    harness.clock.current = Instant.parse("2026-12-15T08:02:00Z")

    names.setShown(true)
    harness.fireAlarmAt("2026-12-15T08:03:00Z")

    assertEquals(listOf<String?>(examplinAtEight), harness.notifier.namesShowing())
  }

  @Test
  fun aReminderSwipedAwayStaysAwayWhenTheChoiceChangesBeforeTheSwipeArrives() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.notifier.clearShade()

    names.setShown(true)

    assertFalse(harness.notifier.isShowing(dueAt))
  }

  @Test
  fun aSnoozedReminderFollowsTheChoiceAsItIsWhenItFires() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.coordinator.onSnooze(dueAt)

    names.setShown(true)
    assertFalse(harness.notifier.isShowing(dueAt))
    harness.fireAlarmAt("2026-12-15T08:15:00Z")

    assertEquals(
      listOf<String?>("Due 08:00 \u00b7 snoozed \u00b7 Examplin 10 mg, 1 tablet"),
      harness.notifier.namesShowing(),
    )
  }

  @Test
  fun aSnoozedReminderAndroidStillListsIsNotShownAgainBeforeItsTime() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    val stillListed = harness.notifier.shown.single()
    harness.coordinator.onSnooze(dueAt)
    harness.notifier.show(stillListed.group, stillListed.snoozed, stillListed.alert)
    harness.notifier.shown.clear()

    names.setShown(true)

    assertEquals(emptyList(), harness.notifier.shown)
  }

  @Test
  fun repeatsAndARestartOfThePhoneKeepTheNames() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    names.setShown(true)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    harness.fireAlarmAt("2026-12-15T08:10:00Z")
    assertEquals(listOf<String?>(examplinAtEight), harness.notifier.namesShowing())

    harness.notifier.clearShade()
    names = FileReminderNames(directory, shownReminders)
    harness.coordinator.onBootCompleted()

    assertEquals(listOf<String?>(examplinAtEight), harness.notifier.namesShowing())
  }

  @Test
  fun aStopRightAfterTheChoiceIsMadeUpForAtTheNextStart() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    names.setShown(true)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    val stoppedBeforeTheUpdate = FileReminderNames(directory, lazy { ShownReminders { error("Tabs was stopped") } })
    assertTrue(stoppedBeforeTheUpdate.setShown(false))
    assertEquals(listOf<String?>(examplinAtEight), harness.notifier.namesShowing())

    names = FileReminderNames(directory, shownReminders)
    harness.coordinator.reschedule()

    assertEquals(listOf<String?>(null), harness.notifier.namesShowing())
    assertFalse(harness.notifier.shown.last().alert)
  }

  @Test
  fun aChoiceThatCannotBeKeptChangesNothing() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    names = FileReminderNames(File(directory, "missing"), shownReminders)

    assertFalse(names.setShown(true))

    assertFalse(names.areShown.value)
    assertEquals(listOf<String?>(null), harness.notifier.namesShowing())
  }

  @Test
  fun aChoiceThatCannotBeSyncedToDiskIsNotThereAtTheNextStart() = runBlocking {
    for (kept in listOf(false, true)) {
      assertTrue(names.setShown(kept))

      directory.setReadable(false)
      assertFalse(names.setShown(!kept))
      directory.setReadable(true)

      assertEquals(kept, names.areShown.value)
      assertEquals(kept, FileReminderNames(directory, shownReminders).areShown.value)
    }
  }

  @Test
  fun anEditedNameChangesInTheReminderShowingWithoutSound() = runBlocking {
    addExamplinAt(LocalTime(8, 0))
    names.setShown(true)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    val medication = harness.medicationRepository.getAll().single()
    harness.medicationRepository.updateDetails(
      medication.id,
      MedicationDetailsUpdate("Sampline", "5 mg", MedicationForm.Tablet, medication.unit),
    )

    harness.coordinator.shownReminders.refresh()

    assertEquals(listOf<String?>("Due 08:00 \u00b7 Sampline 5 mg, 1 tablet"), harness.notifier.namesShowing())
    assertFalse(harness.notifier.shown.last().alert)
  }

  private suspend fun addExamplinAt(time: LocalTime) = harness.addDailyMedication("Examplin", "10 mg", time, "1")
}
