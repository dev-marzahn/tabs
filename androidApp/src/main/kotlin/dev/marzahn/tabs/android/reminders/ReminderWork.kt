package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import dev.marzahn.tabs.android.di.ApplicationScope
import org.koin.core.context.GlobalContext

internal fun BroadcastReceiver.runReminderWork(
  doneBeforeUnlock: suspend (RemindersBeforeUnlock) -> Boolean = { false },
  afterUnlock: suspend (ReminderCoordinator) -> Unit,
) {
  val koin = GlobalContext.get()
  val scope = koin.get<ApplicationScope>()
  val pendingResult = goAsync()
  scope.launch {
    try {
      if (!doneBeforeUnlock(koin.get())) afterUnlock(koin.get())
    } finally {
      pendingResult.finish()
    }
  }
}
