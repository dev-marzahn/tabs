package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import dev.marzahn.tabs.android.workInBackground
import dev.marzahn.tabs.logic.stock.LowStockNotification

internal fun BroadcastReceiver.runReminderWork(
  doneBeforeUnlock: suspend (RemindersBeforeUnlock) -> Boolean = { false },
  afterUnlock: suspend (ReminderCoordinator) -> Unit,
) = workInBackground { koin ->
  if (!doneBeforeUnlock(koin.get())) {
    koin.get<LowStockNotification>().updateAlsoIfRemindersFail { afterUnlock(koin.get()) }
  }
}
