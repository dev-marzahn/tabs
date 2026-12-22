package dev.marzahn.tabs.logic.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal val MIGRATION_3_4 = object : Migration(3, 4) {
  override fun migrate(connection: SQLiteConnection) {
    connection.execSQL(
      """
      CREATE TABLE `stocks` (
        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        `count` TEXT NOT NULL,
        `counted_at_epoch_millis` INTEGER NOT NULL,
        `medication_id` INTEGER NOT NULL,
        FOREIGN KEY(`medication_id`) REFERENCES `medications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
      )
      """.trimIndent(),
    )
    connection.execSQL("CREATE UNIQUE INDEX `index_stocks_medication_id` ON `stocks` (`medication_id`)")
    connection.execSQL(
      """
      CREATE TABLE `refills` (
        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        `quantity` TEXT NOT NULL,
        `stock_id` INTEGER NOT NULL,
        `added_at_epoch_millis` INTEGER NOT NULL,
        FOREIGN KEY(`stock_id`) REFERENCES `stocks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
      )
      """.trimIndent(),
    )
    connection.execSQL("CREATE INDEX `index_refills_stock_id` ON `refills` (`stock_id`)")
    connection.execSQL(
      """
      ALTER TABLE `intakes` ADD COLUMN `stock_id` INTEGER
      REFERENCES `stocks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
      """.trimIndent(),
    )
    connection.execSQL("CREATE INDEX `index_intakes_stock_id` ON `intakes` (`stock_id`)")
  }
}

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
