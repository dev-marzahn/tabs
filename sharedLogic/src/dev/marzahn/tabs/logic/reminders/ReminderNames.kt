package dev.marzahn.tabs.logic.reminders

import kotlinx.coroutines.flow.StateFlow

interface ReminderNames {
  val areShown: StateFlow<Boolean>
  suspend fun setShown(shown: Boolean): Boolean
}
