package dev.marzahn.tabs.logic.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

internal const val TABS_DATABASE_VERSION = 6

@Database(
  entities = [
    MedicationEntity::class,
    ScheduleEntity::class,
    ScheduleTimeEntity::class,
    IntakeEntity::class,
    StockEntity::class,
    RefillEntity::class,
  ],
  version = TABS_DATABASE_VERSION,
  exportSchema = true,
)
@TypeConverters(TabsTypeConverters::class)
@ConstructedBy(TabsDatabaseConstructor::class)
abstract class TabsDatabase : RoomDatabase() {
  abstract fun medicationDao(): MedicationDao
  abstract fun scheduleDao(): ScheduleDao
  abstract fun intakeDao(): IntakeDao
  abstract fun stockDao(): StockDao
  abstract fun recordPageDao(): RecordPageDao
}

@Suppress("KotlinNoActualForExpect")
expect object TabsDatabaseConstructor : RoomDatabaseConstructor<TabsDatabase> {
  override fun initialize(): TabsDatabase
}

fun buildTabsDatabase(builder: RoomDatabase.Builder<TabsDatabase>): TabsDatabase =
  builder
    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .build()
