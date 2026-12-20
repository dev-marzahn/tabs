package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import dev.marzahn.tabs.android.di.ApplicationScope
import org.koin.core.context.GlobalContext

internal fun BroadcastReceiver.runReminderWork(block: suspend (ReminderCoordinator) -> Unit) {
  val koin = GlobalContext.get()
  val coordinator = koin.get<ReminderCoordinator>()
  val scope = koin.get<ApplicationScope>()
  val pendingResult = goAsync()
  scope.launch {
    try {
      block(coordinator)
    } finally {
      pendingResult.finish()
    }
  }
}
