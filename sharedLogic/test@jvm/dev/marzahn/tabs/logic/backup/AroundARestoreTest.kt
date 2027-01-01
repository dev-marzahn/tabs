package dev.marzahn.tabs.logic.backup

import androidx.room.useWriterConnection
import dev.marzahn.tabs.logic.database.ReplacedDataException
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.replaceEveryRow
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import dev.marzahn.tabs.logic.repository.ScheduleEditData
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.stock.quantity
import dev.marzahn.tabs.logic.test.LogicFixture
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

private typealias Tap = suspend LogicFixture.() -> Unit

class AroundARestoreTest {
  private val directory: File = Files.createTempDirectory("tabs-around-a-restore-test").toFile()
  private val driver = CommitWatchingDriver()

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun aTapOnAScreenWithTheOldDataRecordsNothingInTheRestoredDataWithTheSameIds() = withBackupHarness {
    logic.recordWhatOnlyTapsNeed()
    val file = save()
    val restored = database.everyTable()
    backups.restore(open(file).opened())

    for ((name, tap) in everyKindOfTap) {
      assertFailsWith<ReplacedDataException>(name) { logic.tap() }
      assertEquals(restored, database.everyTable(), name)
    }
  }

  @Test
  fun aTapOnTheRestoredDataIsStored() = withBackupHarness {
    logic.recordWhatOnlyTapsNeed()
    val file = save()
    val restored = database.everyTable()

    for ((name, tap) in everyKindOfTap) {
      backups.restore(open(file).opened())
      logic.screenWrites.onlyRestoredDataIsOnScreen(reminders.lastRestoreId)

      logic.tap()

      assertNotEquals(restored, database.everyTable(), name)
    }
  }

  @Test
  fun aScheduleTapOnAMedicationTheRestoreRemovedRecordsNothing() = withBackupHarness {
    val file = save()
    val restored = database.everyTable()
    val removed = logic.schedules
      .addMedicationWithSchedule(newMedication, nineOClock, DayPattern.Daily, LocalDate(2026, 12, 14))
      .schedule
    backups.restore(open(file).opened())

    with(removed) {
      assertFailsWith<ReplacedDataException> { logic.schedules.add(medicationId, times, dayPattern, startDate) }
      assertFailsWith<ReplacedDataException> { logic.schedules.edit(id, times, dayPattern, startDate) }
    }

    assertEquals(restored, database.everyTable())
  }

  @Test
  fun aTapWaitingForARestoreRecordsNothingWhenItWorksAndIsStoredWhenItFails() = withWatchedCommits(directory, driver) {
    val file = save()
    val saved = database.everyTable()

    val tapBeforeAFailure = tapDuringARestoreOf(file, thenFails = true)
    tapBeforeAFailure.await()
    assertNotEquals(saved, database.everyTable())

    val tapBeforeASuccess = tapDuringARestoreOf(file, thenFails = false)
    assertFailsWith<ReplacedDataException> { tapBeforeASuccess.await() }
    assertEquals(saved, database.everyTable())
  }

  @Test
  fun aTapRecordsNothingAfterARestoreThatWasStoredThoughSqliteReportedAnError() =
    withWatchedCommits(directory, driver) {
      val file = save()
      val saved = database.everyTable()
      val opened = open(file).opened()
      val taken = logic.takenNow()
      failAfterTheNextCommit()

      assertEquals(RestoreResult.Restored, backups.restore(opened))

      assertFailsWith<ReplacedDataException> { logic.intakes.record(taken) }
      assertEquals(saved, database.everyTable())
    }

  @Test
  fun aRestoreStoredThoughSqliteReportedAnErrorIsKnownBeforeAWaitingWriteRuns() =
    withWatchedCommits(directory, driver) {
      val opened = open(save()).opened()
      failAfterTheNextCommit()
      val order = mutableListOf<String>()

      coroutineScope {
        database.replaceEveryRow(opened.databasePath, restoreId = 1) {
          launch(start = CoroutineStart.UNDISPATCHED) { database.useWriterConnection { order += "write" } }
          order += "restore known"
        }
      }

      assertEquals(listOf("restore known", "write"), order)
    }

  @Test
  fun aTapHandledOnlyOnceTheRestoredDataIsOnScreenStillRecordsNothing() = runBlocking {
    lateinit var writes: ScreenWrites
    val heldUntilTheRestoredDataShows = object : TransactionRunner {
      override suspend fun <T> runInTransaction(block: suspend () -> T): T {
        writes.onDataReplaced(restoreId = 1)
        writes.onlyRestoredDataIsOnScreen(restoreId = 1)
        return block()
      }
    }
    writes = ScreenWrites(heldUntilTheRestoredDataShows, lastRestoreId = 0)
    var recorded = false

    assertFailsWith<ReplacedDataException> { writes.runInTransaction { recorded = true } }

    assertEquals(false, recorded)
  }

  private fun failAfterTheNextCommit() {
    driver.afterCommit = {
      driver.afterCommit = {}
      failAsWithFullStorage()
    }
  }

  private suspend fun BackupHarness.tapDuringARestoreOf(file: ByteArray, thenFails: Boolean): Deferred<List<Intake>> {
    val opened = open(file).opened()
    val taken = logic.takenNow()
    return supervisorScope {
      lateinit var tap: Deferred<List<Intake>>
      driver.beforeCommit = {
        driver.beforeCommit = {}
        tap = async(start = CoroutineStart.UNDISPATCHED) { logic.intakes.recordAll(listOf(taken)) }
        if (thenFails) failAsWithFullStorage()
      }
      backups.restore(opened)
      tap
    }
  }
}

private suspend fun LogicFixture.examplin() = medications.getAll().single { it.name == "Examplin" }

private suspend fun LogicFixture.scheduleOfExamplin() =
  checkNotNull(schedules.getActiveForMedication(examplin().id))

private suspend fun LogicFixture.samplex() = medications.getAll().single { it.name == "Samplex" }

private suspend fun LogicFixture.unansweredDose() =
  DoseRef(scheduleOfExamplin().id, LocalDateTime(2026, 12, 14, 9, 0))

private suspend fun LogicFixture.takenNow(): Intake.Taken {
  val now = clock.now()
  return Intake.Taken(
    medicationId = examplin().id,
    dose = unansweredDose(),
    takenAt = now,
    amount = Amount.parse("1.25"),
    recordedAt = now,
  )
}

private suspend fun LogicFixture.answeredDose() = checkNotNull(intakes.getAll().firstNotNullOfOrNull { it.dose })

private suspend fun LogicFixture.recordWhatOnlyTapsNeed() {
  unscheduled.record(samplex().id, takenJustNow("2"))
  medications.archive(medications.add(newMedication.copy(name = ARCHIVED, isAsNeeded = true)).id)
}

private suspend fun LogicFixture.archived(name: String) =
  medications.getAll().single { it.name == name && it.isArchived }

private suspend fun LogicFixture.todaysUnscheduledIntake() = unscheduled.forDate(LocalDate(2026, 12, 14)).single()

private fun LogicFixture.takenJustNow(amount: String): UnscheduledIntakeEntry {
  val now = clock.now()
  return UnscheduledIntakeEntry(Amount.parse(amount), takenAt = now, recordedAt = now, TimeZone.UTC)
}

private const val ARCHIVED = "Mockerol"
private const val ARCHIVED_WITHOUT_INTAKES = "Placebrin"
private val newMedication = Medication(name = "Fakeprin", form = MedicationForm.Tablet, unit = "tablet")
private val nineOClock = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("2")))

private val everyKindOfTap: Map<String, Tap> = mapOf(
  "Take" to { intakes.record(takenNow()) },
  "Mark as taken" to {
    val taken = takenNow()
    intakes.recordTakenForDose(unansweredDose(), taken.medicationId, taken.amount, taken.takenAt, taken.recordedAt)
  },
  "Take all" to { intakes.recordAll(listOf(takenNow())) },
  "Clear an answer" to { intakes.clearForDose(answeredDose()) },
  "Log an Unscheduled Intake" to { unscheduled.record(samplex().id, takenJustNow("1")) },
  "Edit an Unscheduled Intake" to { unscheduled.update(todaysUnscheduledIntake().id, takenJustNow("1")) },
  "Remove an Unscheduled Intake" to { unscheduled.delete(todaysUnscheduledIntake().id) },
  "Add an as-needed medication" to { medications.add(newMedication.copy(isAsNeeded = true)) },
  "Add a medication" to {
    schedules.addMedicationWithSchedule(newMedication, nineOClock, DayPattern.Daily, LocalDate(2026, 12, 14))
  },
  "Edit a schedule" to {
    val schedule = scheduleOfExamplin()
    schedules.edit(schedule.id, nineOClock, schedule.dayPattern, schedule.startDate)
  },
  "Edit a medication" to {
    val medication = examplin()
    val schedule = scheduleOfExamplin()
    editor.saveEdit(
      medication.id,
      MedicationDetailsUpdate("Examplin forte", medication.strength, medication.form, medication.unit),
      ScheduleEditData(schedule.times, schedule.dayPattern, schedule.startDate, schedule.endDate),
    )
  },
  "Archive a medication" to { medications.archive(examplin().id) },
  "Restore an archived medication" to { medications.restore(archived(ARCHIVED).id) },
  "Delete a medication" to { medications.delete(archived(ARCHIVED_WITHOUT_INTAKES).id) },
  "Update a count" to { stocks.setCount(examplin().id, quantity("3")) },
  "Add a refill" to { stocks.addRefill(examplin().id, Amount.parse("14")) },
  "Remove a refill" to {
    val stock = checkNotNull(stocks.observe(examplin().id).first())
    stocks.removeRefill(examplin().id, stock.refillsNewestFirst.first().id)
  },
  "Stop keeping stock" to { stocks.stop(examplin().id) },
)
