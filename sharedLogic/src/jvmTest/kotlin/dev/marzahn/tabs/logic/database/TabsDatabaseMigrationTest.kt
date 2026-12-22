package dev.marzahn.tabs.logic.database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@Serializable
private data class RoomSchemaFile(
  val database: RoomSchemaDatabase,
)

@Serializable
private data class RoomSchemaDatabase(
  val entities: List<RoomSchemaEntity>,
  val setupQueries: List<String> = emptyList(),
)

@Serializable
private data class RoomSchemaEntity(
  val tableName: String,
  val createSql: String,
  val indices: List<RoomSchemaIndex> = emptyList(),
)

@Serializable
private data class RoomSchemaIndex(
  val createSql: String,
)

class TabsDatabaseMigrationTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun everyEarlierVersionMigratesWithEveryMedicationScheduleAndIntakeUnchanged() = runBlocking {
    for (version in 1..3) {
      assertMigratesUnchangedFrom(version)
    }
  }

  private suspend fun assertMigratesUnchangedFrom(version: Int) {
    val statements = parseSchemaSqlStatements(locateSchemaFile(version).readText())
    val tempDir = Files.createTempDirectory("tabs-migration-test").toFile()
    val dbFile = File(tempDir, "tabs-v$version.db")

    try {
      seedDatabase(dbFile, version, statements)

      val migratedDb = buildTabsDatabase(Room.databaseBuilder<TabsDatabase>(name = dbFile.absolutePath))
      try {
        migratedDb.medicationDao().getAll()
      } finally {
        migratedDb.close()
      }

      assertRawMigratedRows(dbFile)

      val reopenedDb = buildTabsDatabase(Room.databaseBuilder<TabsDatabase>(name = dbFile.absolutePath))
      try {
        assertMigratedDataAndLaterOperations(reopenedDb)
      } finally {
        reopenedDb.close()
      }
    } finally {
      tempDir.deleteRecursively()
    }
  }

  private fun assertRawMigratedRows(dbFile: File) {
    val connection = BundledSQLiteDriver().open(dbFile.absolutePath)
    try {
      assertRawMedicationAndScheduleRows(connection)
      assertRawScheduleTimesAndIntakeRows(connection)
    } finally {
      connection.close()
    }
  }

  private fun assertRawMedicationAndScheduleRows(connection: androidx.sqlite.SQLiteConnection) {
    connection.prepare(
      "SELECT id, name, strength, form, unit, is_as_needed, archived_at_epoch_millis FROM medications",
    ).use { stmt ->
      assertTrue(stmt.step())
      assertEquals(1L, stmt.getLong(0))
      assertEquals("Examplin", stmt.getText(1))
      assertEquals("50 mg", stmt.getText(2))
      assertEquals("Tablet", stmt.getText(3))
      assertEquals("tablet", stmt.getText(4))
      assertEquals(0L, stmt.getLong(5))
      assertTrue(stmt.isNull(6))
      assertFalse(stmt.step())
    }

    connection.prepare(
      """
      SELECT id, medication_id, day_pattern_type, weekdays_iso, interval_days,
             start_date, end_date, effective_from_epoch_millis,
             effective_until_epoch_millis, closed_by_archive, pattern_anchor_date, retained_unit
      FROM schedules
      """.trimIndent(),
    ).use { stmt ->
      assertTrue(stmt.step())
      assertEquals(10L, stmt.getLong(0))
      assertEquals(1L, stmt.getLong(1))
      assertEquals("DAILY", stmt.getText(2))
      assertTrue(stmt.isNull(3))
      assertTrue(stmt.isNull(4))
      assertEquals("2026-05-01", stmt.getText(5))
      assertTrue(stmt.isNull(6))
      assertEquals(1777615200000L, stmt.getLong(7))
      assertTrue(stmt.isNull(8))
      assertEquals(0L, stmt.getLong(9))
      assertTrue(stmt.isNull(10))
      assertTrue(stmt.isNull(11))
      assertFalse(stmt.step())
    }
  }

  private fun assertRawScheduleTimesAndIntakeRows(connection: androidx.sqlite.SQLiteConnection) {
    connection.prepare(
      "SELECT id, schedule_id, hour, minute, amount FROM schedule_times ORDER BY id ASC",
    ).use { stmt ->
      assertTrue(stmt.step())
      assertEquals(100L, stmt.getLong(0))
      assertEquals(10L, stmt.getLong(1))
      assertEquals(8L, stmt.getLong(2))
      assertEquals(0L, stmt.getLong(3))
      assertEquals("0.5", stmt.getText(4))

      assertTrue(stmt.step())
      assertEquals(101L, stmt.getLong(0))
      assertEquals(10L, stmt.getLong(1))
      assertEquals(20L, stmt.getLong(2))
      assertEquals(0L, stmt.getLong(3))
      assertEquals("1", stmt.getText(4))
      assertFalse(stmt.step())
    }

    connection.prepare(
      """
      SELECT id, medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis, logged_at_epoch_millis, amount
      FROM intakes
      """.trimIndent(),
    ).use { stmt ->
      assertTrue(stmt.step())
      assertEquals(200L, stmt.getLong(0))
      assertEquals(1L, stmt.getLong(1))
      assertEquals(10L, stmt.getLong(2))
      assertEquals("2026-05-01T08:00", stmt.getText(3))
      assertEquals("Taken", stmt.getText(4))
      assertEquals(1777622700000L, stmt.getLong(5))
      assertTrue(stmt.isNull(6))
      assertEquals("0.5", stmt.getText(7))
      assertFalse(stmt.step())
    }
  }

  private suspend fun assertMigratedDataAndLaterOperations(migratedDb: TabsDatabase) {
    val clock = FakeClock(Instant.parse("2026-05-02T12:00:00Z"))
    val scheduler = FakeReminderScheduler()
    val timeZoneProvider = TimeZoneProvider { TimeZone.UTC }
    val tx = RoomTransactionRunner(migratedDb)
    val versioning = ScheduleVersioning(migratedDb.scheduleDao())
    val schedules = ScheduleRepository(
      migratedDb.scheduleDao(),
      versioning,
      migratedDb.medicationDao(),
      tx,
      scheduler,
      clock,
      timeZoneProvider,
    )
    val medications = MedicationRepository(
      migratedDb.medicationDao(),
      migratedDb.stockDao(),
      versioning,
      migratedDb.intakeDao(),
      tx,
      scheduler,
      clock,
    )
    val intakes = IntakeRepository(migratedDb.intakeDao(), migratedDb.scheduleDao(), scheduler, clock, timeZoneProvider)
    val unscheduled = UnscheduledIntakeRepository(
      migratedDb.intakeDao(),
      migratedDb.medicationDao(),
      tx,
      clock,
      timeZoneProvider,
    )
    val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)

    val med = medications.getAll().single()
    assertEquals("Examplin", med.name)
    assertEquals("50 mg", med.strength)
    assertEquals(MedicationForm.Tablet, med.form)
    assertEquals("tablet", med.unit)
    assertFalse(med.isAsNeeded)
    assertNull(med.archivedAt)

    val schedule = schedules.getAll().single()
    assertEquals(med.id, schedule.medicationId)
    assertEquals(DayPattern.Daily, schedule.dayPattern)
    assertEquals(LocalDate(2026, 5, 1), schedule.startDate)
    assertNull(schedule.endDate)
    assertEquals(Instant.parse("2026-05-01T06:00:00Z"), schedule.effectiveFrom)
    assertNull(schedule.closed)
    assertNull(schedule.patternAnchorDate)
    assertEquals(listOf(LocalTime(8, 0), LocalTime(20, 0)), schedule.times.map { it.time })
    assertEquals(listOf(Amount.parse("0.5"), Amount.parse("1")), schedule.times.map { it.amount })

    val intake = intakes.getAll().single() as Intake.Taken
    assertEquals(med.id, intake.medicationId)
    assertEquals(DoseRef(schedule.id, LocalDateTime(2026, 5, 1, 8, 0)), intake.dose)
    assertEquals(Instant.parse("2026-05-01T08:05:00Z"), intake.takenAt)
    assertEquals(Instant.parse("2026-05-01T08:05:00Z"), intake.recordedAt)
    assertEquals(Amount.parse("0.5"), intake.amount)

    assertStockStartsEmptyAndCountsDown(migratedDb, clock, unscheduled, med.id)
    assertEquals(2, doses.forDate(LocalDate(2026, 5, 2), TimeZone.UTC).size)
    assertTrue(medications.archive(med.id).medication.isArchived)
  }

  private suspend fun assertStockStartsEmptyAndCountsDown(
    migratedDb: TabsDatabase,
    clock: FakeClock,
    unscheduled: UnscheduledIntakeRepository,
    medicationId: Long,
  ) {
    val stocks =
      StockRepository(migratedDb.medicationDao(), migratedDb.stockDao(), RoomTransactionRunner(migratedDb), clock)
    assertNull(stocks.observe(medicationId).first())
    stocks.setCount(medicationId, StockQuantity.parse("10"))

    val extra = unscheduled.record(
      medicationId,
      UnscheduledIntakeEntry(Amount.parse("0.5"), clock.current, clock.current, TimeZone.UTC),
    )
    assertNull(extra.dose)
    assertEquals(StockLevel.Left(StockQuantity.parse("9.5")), stocks.observe(medicationId).first()?.level)
  }

  private fun seedDatabase(dbFile: File, version: Int, statements: List<String>) {
    val connection = BundledSQLiteDriver().open(dbFile.absolutePath)
    try {
      for (sql in statements) {
        connection.execSQL(sql)
      }
      connection.execSQL("PRAGMA user_version = $version")
      connection.execSQL(
        """
        INSERT INTO medications (id, name, strength, form, unit)
        VALUES (1, 'Examplin', '50 mg', 'Tablet', 'tablet')
        """.trimIndent(),
      )
      connection.execSQL(
        """
        INSERT INTO schedules (
          id, medication_id, day_pattern_type, weekdays_iso, interval_days,
          start_date, end_date, effective_from_epoch_millis
        ) VALUES (
          10, 1, 'DAILY', NULL, NULL,
          '2026-05-01', NULL, 1777615200000
        )
        """.trimIndent(),
      )
      connection.execSQL(
        """
        INSERT INTO schedule_times (id, schedule_id, hour, minute, amount)
        VALUES (100, 10, 8, 0, '0.5'), (101, 10, 20, 0, '1')
        """.trimIndent(),
      )
      connection.execSQL(
        """
        INSERT INTO intakes (
          id, medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis, amount
        ) VALUES (
          200, 1, 10, '2026-05-01T08:00', 'Taken', 1777622700000, '0.5'
        )
        """.trimIndent(),
      )
    } finally {
      connection.close()
    }
  }

  private fun locateSchemaFile(version: Int): File {
    val relative = "schemas/dev.marzahn.tabs.logic.database.TabsDatabase/$version.json"
    val candidates = listOf(File(relative), File("sharedLogic/$relative"))
    return requireNotNull(candidates.firstOrNull { it.isFile }) {
      "Exported schema $version not found"
    }
  }

  private fun parseSchemaSqlStatements(schemaJson: String): List<String> {
    val parsed = json.decodeFromString<RoomSchemaFile>(schemaJson)
    return buildList {
      for (entity in parsed.database.entities) {
        add(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
        for (index in entity.indices) {
          add(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
        }
      }
      addAll(parsed.database.setupQueries)
    }
  }
}
