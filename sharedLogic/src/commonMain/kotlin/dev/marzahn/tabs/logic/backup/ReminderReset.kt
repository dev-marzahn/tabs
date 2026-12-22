package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.lastRestoreId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

interface ReminderReset {
  val restoreWithUnsetReminders: StateFlow<Int?>

  suspend fun resetAfter(replaceData: suspend (restoreId: Int) -> Unit): Boolean
}

enum class DataInTabs { Restored, FromBeforeTheRestore }

class RemindersAfterRestore(reminders: ReminderReset, database: TabsDatabase) {
  val notSetFor: Flow<DataInTabs?> = reminders.restoreWithUnsetReminders.map { restoreId ->
    when (restoreId) {
      null -> null
      database.lastRestoreId() -> DataInTabs.Restored
      else -> DataInTabs.FromBeforeTheRestore
    }
  }
}
