package dev.marzahn.tabs.logic.database

import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.march
import dev.marzahn.tabs.logic.test.plannedHoursOn
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

private const val EXAMPLIN = 1L

private val clockSetBackTo = march(18, 12)
private val activeVersionStart = march(20, 12, 1)

private val beforeTheEdit =
  StoredSchedule(id = 1, from = march(10, 7), until = activeVersionStart, lastHour = 20)
private val archivedWithTheClockBack = archive(id = 2, from = activeVersionStart)

class ArchiveTimeMigrationTest {
  private val directory: File = Files.createTempDirectory("tabs-archive-time-test").toFile()

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun anArchiveStoredWithTheClockBackLeavesTheArchivedDaysEmptyAfterARestore() {
    val file = storedByAnEarlierBuild {
      storeMedication(EXAMPLIN, clockSetBackTo, beforeTheEdit, archivedWithTheClockBack)
    }

    file.assertRestoringExamplinLeavesTheArchivedDaysEmpty()
  }

  @Test
  fun unitChangesWhileArchivedStillLeaveTheArchivedDaysEmptyAfterARestore() {
    val file = storedByAnEarlierBuild {
      storeMedication(
        EXAMPLIN,
        clockSetBackTo,
        beforeTheEdit.copy(retainedUnit = "tablet"),
        archivedWithTheClockBack.copy(retainedUnit = "tablet"),
        archive(id = 3, from = march(19, 10), retainedUnit = "capsule"),
        archive(id = 4, from = march(19, 11)),
      )
    }

    file.assertRestoringExamplinLeavesTheArchivedDaysEmpty()
  }

  @Test
  fun onlyTheEndOfAnArchiveStoredWithTheClockBackChanges() {
    val file = storedByAnEarlierBuild {
      storeMedication(EXAMPLIN, clockSetBackTo, beforeTheEdit, archivedWithTheClockBack)
      storeTakenIntake(EXAMPLIN, beforeTheEdit.id, takenAt = march(17, 8, 5))
      storeArchivesToKeep()
    }
    val before = file.storedRecords()

    file.withUpdatedTabs(now = march(21, 12)) { medications.getAll() }

    val expectedEnds = before.scheduleEnds + (archivedWithTheClockBack.id to clockSetBackTo)
    assertEquals(before.copy(scheduleEnds = expectedEnds), file.storedRecords())
  }

  private fun storedByAnEarlierBuild(store: SQLiteConnection.() -> Unit): File {
    val file = File(directory, "tabs.db")
    createDatabaseOfVersion(4, file, store)
    return file
  }
}

private fun SQLiteConnection.storeArchivesToKeep() {
  val archivedAtTheRightTimeThenUnitChanged = arrayOf(
    archive(id = 20, from = march(10, 7), until = march(18, 12), retainedUnit = "capsule"),
    archive(id = 21, from = march(20, 9)),
  )
  val alreadyRestored = arrayOf(
    archive(id = 30, from = activeVersionStart),
    StoredSchedule(id = 31, from = march(18, 13), until = null),
  )
  val restoredAndArchivedAgain = arrayOf(
    archive(id = 40, from = activeVersionStart),
    archive(id = 41, from = march(18, 13), until = march(19, 12)),
  )
  val restoredAndArchivedAgainThenUnitChanged = arrayOf(
    archive(id = 50, from = activeVersionStart, retainedUnit = "capsule"),
    archive(id = 51, from = march(18, 13), until = march(19, 12), retainedUnit = "capsule"),
    archive(id = 52, from = march(20, 9)),
  )
  storeMedication(id = 2, archivedAt = march(18, 12), *archivedAtTheRightTimeThenUnitChanged)
  storeMedication(id = 3, archivedAt = null, *alreadyRestored)
  storeMedication(id = 4, archivedAt = march(19, 12), *restoredAndArchivedAgain)
  storeMedication(id = 5, archivedAt = march(19, 12), *restoredAndArchivedAgainThenUnitChanged)
}

private fun archive(id: Long, from: Instant, until: Instant = from, retainedUnit: String? = null) =
  StoredSchedule(id, from, until, closedByArchive = true, retainedUnit = retainedUnit)

private fun File.assertRestoringExamplinLeavesTheArchivedDaysEmpty() =
  withUpdatedTabs(now = march(21, 12)) {
    medications.restore(EXAMPLIN)

    assertEquals(listOf(8, 20), plannedHoursOn(march(17)))
    for (day in 18..20) {
      assertEquals(emptyList(), plannedHoursOn(march(day)), "March $day")
    }
    assertEquals(listOf(21), plannedHoursOn(march(21)))
  }

private fun File.withUpdatedTabs(now: Instant, block: suspend LogicFixture.() -> Unit) = runBlocking {
  val db = buildTabsDatabase(Room.databaseBuilder<TabsDatabase>(name = absolutePath))
  try {
    LogicFixture(db, now).block()
  } finally {
    db.close()
  }
}
