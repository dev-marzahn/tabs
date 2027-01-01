package dev.marzahn.tabs.logic.backup

import androidx.room.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.quantity
import dev.marzahn.tabs.logic.test.LogicFixture
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RestoreBackupTest {
  private val directory: File = Files.createTempDirectory("tabs-restore-test").toFile()

  @AfterTest
  fun deleteDirectory() {
    directory.deleteRecursively()
  }

  @Test
  fun aFileRestoredOnAnotherInstallGivesBackEveryRecordHistoryAdherenceAndStockLeft() = withBackupHarness {
    val file = save(PASSWORD)
    val saved = database.everyTable()
    val shown = logic.whatTheUserSees()
    saved.forEach { (table, rows) -> assertTrue(rows.isNotEmpty(), "No $table in the backup") }

    withBackupHarness {
      recordOnlyInThisInstall()
      val opened = open(file, PASSWORD).opened()

      assertEquals(RestoreResult.Restored, backups.restore(opened))

      assertEquals(saved, database.everyTable())
      assertEquals(shown, logic.whatTheUserSees())
      assertEquals(emptyList(), stagedFiles)
    }
  }

  @Test
  fun aFileFromBeforeStockLeavesNoStock() = withBackupHarness {
    val file = checkNotNull(javaClass.getResource("/backup/database3.tabsbackup")).readBytes()
    assertTrue(database.records().stocks.isNotEmpty())

    assertEquals(RestoreResult.Restored, backups.restore(open(file).opened()))

    val tables = database.everyTable()
    assertEquals(3, tables.getValue("medications").size)
    assertEquals(emptyList(), tables.getValue("stocks"))
    assertEquals(emptyList(), tables.getValue("refills"))
  }

  @Test
  fun aScreenShowingTheOldDataShowsTheRestoredData() = withBackupHarness {
    val file = save()
    recordOnlyInThisInstall()
    val opened = open(file).opened()
    coroutineScope {
      val shown = database.medicationDao().observeAll().produceIn(this)
      assertTrue(shown.receive().any { it.name == ONLY_HERE })

      backups.restore(opened)

      assertFalse(shown.receive().any { it.name == ONLY_HERE })
      shown.cancel()
    }
  }

  @Test
  fun aScreenShowingIntakesIsToldOfARestoreOfTheSameNumberOfThem() = withBackupHarness {
    val opened = open(save()).opened()
    coroutineScope {
      val changes = logic.intakes.observeChanges().produceIn(this)
      changes.receive()

      backups.restore(opened)

      withTimeout(10.seconds) { changes.receive() }
      changes.cancel()
    }
  }

  @Test
  fun aRestoreCutOffBeforeItsCommitLeavesTheOldDataAndAfterItTheRestoredData() {
    val driver = CommitWatchingDriver()
    withBackupHarness(databaseIn("live", driver)) {
      val file = save()
      val saved = database.everyTable()
      recordOnlyInThisInstall()
      val old = database.everyTable()
      assertNotEquals(saved, old)
      val opened = open(file).opened()
      driver.beforeCommit = { File(directory, "live").copyRecursively(File(directory, "before")) }

      backups.restore(opened)
      File(directory, "live").copyRecursively(File(directory, "after"))

      assertEquals(old, everyTableAfterAStart("before"))
      assertEquals(saved, everyTableAfterAStart("after"))
    }
  }

  @Test
  fun aRestoreThatFailsSaysSoKeepsTheOldDataAndCanBeTriedAgain() {
    val driver = CommitWatchingDriver()
    withBackupHarness(databaseIn("live", driver)) {
      val file = save()
      val saved = database.everyTable()
      recordOnlyInThisInstall()
      val old = database.everyTable()
      val connectionSettings = database.connectionSettings()
      val opened = open(file).opened()
      driver.beforeCommit = ::failAsWithFullStorage

      assertEquals(RestoreResult.NothingRestored, backups.restore(opened))
      assertEquals(old, database.everyTable())
      assertEquals(connectionSettings, database.connectionSettings())

      driver.beforeCommit = {}
      assertEquals(RestoreResult.Restored, backups.restore(opened))
      assertEquals(saved, database.everyTable())
      assertEquals(connectionSettings, database.connectionSettings())
    }
  }

  @Test
  fun unsetRemindersAreToldWithTheDataThatIsThereUntilTheyAreSet() = withBackupHarness {
    val file = save()
    val afterRestore = RemindersAfterRestore(reminders, database)
    assertNull(afterRestore.notSetFor.first())

    reminders.canSetReminders = false
    assertEquals(RestoreResult.RestoredWithoutReminders, backups.restore(open(file).opened()))
    assertEquals(DataInTabs.Restored, afterRestore.notSetFor.first())

    reminders.restoreWithUnsetReminders.value = CUT_OFF_RESTORE
    assertEquals(DataInTabs.FromBeforeTheRestore, afterRestore.notSetFor.first())

    reminders.restoreWithUnsetReminders.value = null
    assertNull(afterRestore.notSetFor.first())
  }

  @Test
  fun aScreenThatClosesDoesNotStopARestoreHalfway() = withBackupHarness {
    val file = save()
    val saved = database.everyTable()
    recordOnlyInThisInstall()
    val opened = open(file).opened()

    coroutineScope {
      val screen = launch { backups.restore(opened) }
      yield()
      screen.cancelAndJoin()
    }

    assertEquals(saved, database.everyTable())
    assertEquals(emptyList(), stagedFiles)
  }

  private fun databaseIn(name: String, driver: SQLiteDriver): TabsDatabase =
    databaseBuilderAt(File(directory, name).apply { mkdirs() }.resolve("tabs.db").path).setDriver(driver).build()

  private suspend fun everyTableAfterAStart(name: String): Map<String, List<List<String?>>> {
    val database = buildTabsDatabase(databaseBuilderAt(File(directory, "$name/tabs.db").path))
    return try {
      database.everyTable()
    } finally {
      database.close()
    }
  }

  private companion object {
    const val CUT_OFF_RESTORE = 99
  }
}

private const val ONLY_HERE = "Fakeprin"

internal suspend fun BackupHarness.recordOnlyInThisInstall() {
  val medication = logic.medications.add(Medication(name = ONLY_HERE, form = MedicationForm.Tablet, unit = "tablet"))
  logic.stocks.setCount(medication.id, quantity("5"))
}

private suspend fun LogicFixture.whatTheUserSees(): List<Any?> {
  val days = (0..4).map { LocalDate(2026, 12, 10) + DatePeriod(days = it) }
  return days.map { history.dayLog(it) } +
    history.adherenceWindows(shortDays = 7, longDays = 30) +
    stocks.observeLevelsByMedication().first()
}

private suspend fun TabsDatabase.connectionSettings(): List<List<String?>> =
  listOf("foreign_keys", "synchronous").flatMap { rowsOf("PRAGMA $it") }

internal suspend fun TabsDatabase.everyTable(): Map<String, List<List<String?>>> =
  rowsOf("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite%' AND name NOT LIKE 'room%'")
    .associate { (table) -> checkNotNull(table) to rowsOf("SELECT * FROM $table ORDER BY id") }

private suspend fun TabsDatabase.rowsOf(query: String): List<List<String?>> =
  useReaderConnection { connection ->
    connection.usePrepared(query) { statement ->
      buildList {
        while (statement.step()) {
          add(List(statement.getColumnCount()) { if (statement.isNull(it)) null else statement.getText(it) })
        }
      }
    }
  }

internal fun withWatchedCommits(
  directory: File,
  driver: CommitWatchingDriver,
  block: suspend BackupHarness.() -> Unit,
) = withBackupHarness(databaseBuilderAt(File(directory, "tabs.db").path).setDriver(driver).build(), block)

internal fun failAsWithFullStorage(): Nothing =
  throw SQLiteException("Error code: 13, message: database or disk is full")

internal class CommitWatchingDriver(private val driver: SQLiteDriver = BundledSQLiteDriver()) : SQLiteDriver {
  var beforeCommit: () -> Unit = {}
  var afterCommit: () -> Unit = {}

  override fun open(fileName: String): SQLiteConnection {
    val connection = driver.open(fileName)
    return object : SQLiteConnection by connection {
      override fun prepare(sql: String): SQLiteStatement {
        val statement = connection.prepare(sql)
        return if (sql.startsWith("END")) WatchedCommit(statement) else statement
      }
    }
  }

  private inner class WatchedCommit(private val commit: SQLiteStatement) : SQLiteStatement by commit {
    override fun step(): Boolean {
      beforeCommit()
      return commit.step().also { afterCommit() }
    }
  }
}
