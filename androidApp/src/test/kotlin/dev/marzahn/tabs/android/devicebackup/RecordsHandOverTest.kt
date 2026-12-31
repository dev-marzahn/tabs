package dev.marzahn.tabs.android.devicebackup

import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest
import dev.marzahn.tabs.android.reminders.ReminderCoordinatorTest.TestHarness
import dev.marzahn.tabs.android.reminders.onDismissed
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class RecordsHandOverTest {
  private val directory: File = Files.createTempDirectory("tabs-hand-over-test").toFile()
  private val records = File(directory, "device-backup/records.tabsbackup")
  private val eightAm = LocalDateTime(2026, 12, 15, 8, 0)

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun aDoseDueJustBeforeALongBackupStartsIsRemindedOfOnceItIsSent() = withDoseAtEight {
    clock.current = Instant.parse("2026-12-15T08:00:00.300Z")

    handOver().run(mayLeaveThePhone = true) {
      assertTrue(records.exists())
      clock.current = Instant.parse("2026-12-15T08:01:10Z")
    }

    assertEquals(eightAm, notifier.shown.single().group.dueAt)
    assertFalse(records.exists())
  }

  @Test
  fun aDoseDueDuringARefusedBackupIsRemindedOfAndAnEarlierBackupsLeftoverIsGone() = withDoseAtEight {
    records.parentFile?.mkdirs()
    records.writeText("left by a backup that was killed")
    clock.current = Instant.parse("2026-12-15T08:01:10Z")

    handOver().run(mayLeaveThePhone = false) { error("Nothing may be sent") }

    assertEquals(eightAm, notifier.shown.single().group.dueAt)
    assertFalse(records.exists())
  }

  @Test
  fun aDoseDueDuringABackupThatCantBeWrittenOrSentIsRemindedOf() {
    val storageFull: suspend (File) -> Unit = { throw IOException("Full") }
    val failures = listOf<suspend TestHarness.() -> Unit>(
      { handOver(storageFull).run(mayLeaveThePhone = true) {} },
      { handOver().run(mayLeaveThePhone = true) { throw IOException("Cut off") } },
    )
    for (failure in failures) {
      withDoseAtEight {
        clock.current = Instant.parse("2026-12-15T08:01:10Z")

        assertFailsWith<IOException> { failure() }

        assertEquals(eightAm, notifier.shown.single().group.dueAt)
        assertFalse(records.exists())
      }
    }
  }

  @Test
  fun aReminderDismissedBeforeABackupInItsMinuteStaysAway() = withDoseAtEight {
    fireAlarmAt("2026-12-15T08:00:00Z")
    clock.current = Instant.parse("2026-12-15T08:00:10Z")
    coordinator.onDismissed(eightAm)

    handOver().run(mayLeaveThePhone = true) {}

    assertEquals(emptySet(), notifier.showing())
  }

  @Test
  fun aSentBackupStaysGoodWhenTheRemindersCantBeCaughtUpOn() = withDoseAtEight {
    val catchUpFailures = mutableListOf<Throwable>()
    var isSent = false
    stateStore.isFull = true

    handOver(onCatchUpFailed = catchUpFailures::add).run(mayLeaveThePhone = true) { isSent = true }

    assertTrue(isSent)
    assertEquals(1, catchUpFailures.size)
  }

  private fun TestHarness.handOver(
    writeRecords: suspend (File) -> Unit = { it.writeText("records") },
    onCatchUpFailed: (Throwable) -> Unit = { throw it },
  ) = RecordsHandOver(records, writeRecords, coordinator::onAlarmsHeldBack, onCatchUpFailed)

  private fun withDoseAtEight(block: suspend TestHarness.() -> Unit) = runBlocking {
    val harness = ReminderCoordinatorTest.createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.block()
  }
}
