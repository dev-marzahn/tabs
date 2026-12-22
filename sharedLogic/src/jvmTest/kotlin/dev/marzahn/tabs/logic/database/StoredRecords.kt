package dev.marzahn.tabs.logic.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlin.time.Instant

internal data class StoredSchedule(
  val id: Long,
  val from: Instant,
  val until: Instant?,
  val closedByArchive: Boolean = false,
  val lastHour: Int = 21,
  val retainedUnit: String? = null,
)

internal data class StoredRecords(
  val scheduleEnds: Map<Long, Instant?>,
  val everythingElse: List<List<List<String?>>>,
)

private val queriesForEverythingElse = listOf(
  "SELECT id, name, strength, form, unit, is_as_needed, archived_at_epoch_millis FROM medications ORDER BY id",
  """
  SELECT id, medication_id, day_pattern_type, weekdays_iso, interval_days, start_date, end_date,
         effective_from_epoch_millis, closed_by_archive, pattern_anchor_date, retained_unit
  FROM schedules ORDER BY id
  """.trimIndent(),
  "SELECT id, schedule_id, hour, minute, amount FROM schedule_times ORDER BY id",
  """
  SELECT id, medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis, logged_at_epoch_millis,
         amount, stock_id
  FROM intakes ORDER BY id
  """.trimIndent(),
)

internal fun File.storedRecords(): StoredRecords =
  BundledSQLiteDriver().open(absolutePath).use { connection ->
    StoredRecords(
      scheduleEnds = connection.scheduleEnds(),
      everythingElse = queriesForEverythingElse.map(connection::rowsOf),
    )
  }

internal fun SQLiteConnection.storeMedication(id: Long, archivedAt: Instant?, vararg schedules: StoredSchedule) {
  execSQL(
    """
    INSERT INTO medications (id, name, form, unit, archived_at_epoch_millis)
    VALUES ($id, 'Examplin $id', 'Tablet', 'tablet', ${archivedAt?.toEpochMilliseconds()})
    """.trimIndent(),
  )
  schedules.forEach { storeSchedule(medicationId = id, it) }
}

internal fun SQLiteConnection.storeTakenIntake(medicationId: Long, scheduleId: Long, takenAt: Instant) =
  execSQL(
    """
    INSERT INTO intakes (medication_id, schedule_id, scheduled_at, kind, recorded_at_epoch_millis, amount)
    VALUES ($medicationId, $scheduleId, '2026-03-17T08:00', 'Taken', ${takenAt.toEpochMilliseconds()}, '1')
    """.trimIndent(),
  )

private fun SQLiteConnection.storeSchedule(medicationId: Long, schedule: StoredSchedule) {
  execSQL(
    """
    INSERT INTO schedules (
      id, medication_id, day_pattern_type, start_date, effective_from_epoch_millis,
      effective_until_epoch_millis, closed_by_archive, retained_unit
    ) VALUES (
      ${schedule.id}, $medicationId, 'DAILY', '2026-03-10', ${schedule.from.toEpochMilliseconds()},
      ${schedule.until?.toEpochMilliseconds()}, ${schedule.closedByArchive},
      ${schedule.retainedUnit?.let { "'$it'" }}
    )
    """.trimIndent(),
  )
  execSQL(
    """
    INSERT INTO schedule_times (schedule_id, hour, minute, amount)
    VALUES (${schedule.id}, 8, 0, '1'), (${schedule.id}, ${schedule.lastHour}, 0, '1')
    """.trimIndent(),
  )
}

private fun SQLiteConnection.scheduleEnds(): Map<Long, Instant?> =
  prepare("SELECT id, effective_until_epoch_millis FROM schedules").use { statement ->
    buildMap {
      while (statement.step()) {
        val end = if (statement.isNull(1)) null else Instant.fromEpochMilliseconds(statement.getLong(1))
        put(statement.getLong(0), end)
      }
    }
  }

private fun SQLiteConnection.rowsOf(query: String): List<List<String?>> =
  prepare(query).use { statement ->
    buildList {
      while (statement.step()) {
        add(List(statement.getColumnCount()) { if (statement.isNull(it)) null else statement.getText(it) })
      }
    }
  }
