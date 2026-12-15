package dev.marzahn.tabs.logic.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

private const val DATABASE_FILE_NAME = "tabs.db"

fun createTabsDatabaseBuilder(context: Context): RoomDatabase.Builder<TabsDatabase> {
  val appContext = context.applicationContext
  val dbFile = appContext.getDatabasePath(DATABASE_FILE_NAME)
  return Room.databaseBuilder<TabsDatabase>(
    context = appContext,
    name = dbFile.absolutePath,
  )
}
