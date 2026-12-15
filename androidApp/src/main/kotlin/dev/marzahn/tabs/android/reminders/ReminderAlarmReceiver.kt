package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.marzahn.tabs.android.di.ApplicationScope
import org.koin.core.context.GlobalContext
import kotlin.time.Instant

internal fun BroadcastReceiver.goAsyncWork(
  scope: ApplicationScope,
  block: suspend () -> Unit,
) {
  val pendingResult = goAsync()
  scope.launch {
    try {
      block()
    } finally {
      pendingResult.finish()
    }
  }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ReminderIntents.ACTION_ALARM_FIRED) return
    val scheduledFireAt = intent
      .takeIf { it.hasExtra(ReminderIntents.EXTRA_SCHEDULED_FIRE_AT_MILLIS) }
      ?.getLongExtra(ReminderIntents.EXTRA_SCHEDULED_FIRE_AT_MILLIS, 0L)
      ?.let(Instant::fromEpochMilliseconds)
    val koin = GlobalContext.get()
    val coordinator = koin.get<ReminderCoordinator>()
    val scope = koin.get<ApplicationScope>()
    goAsyncWork(scope) { coordinator.onAlarmFired(scheduledFireAt) }
  }
}
