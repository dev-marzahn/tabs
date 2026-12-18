package dev.marzahn.tabs.logic.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal val MIGRATION_2_3 = object : Migration(2, 3) {
  override fun migrate(connection: SQLiteConnection) {
    connection.execSQL("ALTER TABLE `schedules` ADD COLUMN `retained_unit` TEXT")
  }
}

internal val MIGRATION_1_2 = object : Migration(1, 2) {
  override fun migrate(connection: SQLiteConnection) {
    connection.execSQL(
      "ALTER TABLE `medications` ADD COLUMN `is_as_needed` INTEGER NOT NULL DEFAULT 0",
    )
    connection.execSQL(
      "ALTER TABLE `medications` ADD COLUMN `archived_at_epoch_millis` INTEGER",
    )
    connection.execSQL(
      "ALTER TABLE `schedules` ADD COLUMN `effective_until_epoch_millis` INTEGER",
    )
    connection.execSQL(
      "ALTER TABLE `schedules` ADD COLUMN `closed_by_archive` INTEGER NOT NULL DEFAULT 0",
    )
    connection.execSQL(
      "ALTER TABLE `schedules` ADD COLUMN `pattern_anchor_date` TEXT",
    )
    connection.execSQL(
      "ALTER TABLE `intakes` ADD COLUMN `logged_at_epoch_millis` INTEGER",
    )
  }
}
