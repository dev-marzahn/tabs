package dev.marzahn.tabs.logic.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal val MIGRATION_5_6 = object : Migration(5, 6) {
  override fun migrate(connection: SQLiteConnection) {
    connection.execSQL("ALTER TABLE `stocks` ADD COLUMN `warning_period_days` INTEGER NOT NULL DEFAULT 7")
    connection.execSQL("ALTER TABLE `stocks` ADD COLUMN `warning_count` TEXT")
  }
}

internal val MIGRATION_4_5 = object : Migration(4, 5) {
  override fun migrate(connection: SQLiteConnection) {
    connection.execSQL(
      """
      WITH `versions` AS (
        SELECT
          `id`,
          `medication_id`,
          LAG(`closed_by_archive`, 1, 0) OVER `earlier_first`
            AND `retained_unit` IS NOT LAG(`retained_unit`) OVER `earlier_first`
            AS `added_by_unit_change_while_archived`
        FROM `schedules`
        WINDOW `earlier_first` AS (PARTITION BY `medication_id` ORDER BY `id`)
      ),
      `closed_by_latest_archive` AS (
        SELECT MAX(`id`) AS `id`
        FROM `versions`
        WHERE NOT `added_by_unit_change_while_archived`
        GROUP BY `medication_id`
      )
      UPDATE `schedules`
      SET `effective_until_epoch_millis` = `medications`.`archived_at_epoch_millis`
      FROM `medications`
      WHERE `medications`.`id` = `schedules`.`medication_id`
        AND `schedules`.`id` IN (SELECT `id` FROM `closed_by_latest_archive`)
        AND `schedules`.`effective_until_epoch_millis` = `schedules`.`effective_from_epoch_millis`
        AND `schedules`.`effective_until_epoch_millis` > `medications`.`archived_at_epoch_millis`
      """.trimIndent(),
    )
  }
}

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
