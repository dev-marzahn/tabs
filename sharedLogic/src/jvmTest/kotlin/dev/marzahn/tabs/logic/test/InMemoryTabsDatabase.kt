package dev.marzahn.tabs.logic.test

import androidx.room.Room
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase

internal fun createInMemoryTabsDatabase(): TabsDatabase =
  buildTabsDatabase(Room.inMemoryDatabaseBuilder<TabsDatabase>())
