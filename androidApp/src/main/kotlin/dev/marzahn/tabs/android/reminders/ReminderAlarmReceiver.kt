package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.time.Instant

class ReminderAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ReminderIntents.ACTION_ALARM_FIRED) return
    val scheduledFireAt = intent
      .takeIf { it.hasExtra(ReminderIntents.EXTRA_SCHEDULED_FIRE_AT_MILLIS) }
      ?.getLongExtra(ReminderIntents.EXTRA_SCHEDULED_FIRE_AT_MILLIS, 0L)
      ?.let(Instant::fromEpochMilliseconds)
    runReminderWork(doneBeforeUnlock = { it.reschedule() }) { it.onAlarmFired(scheduledFireAt) }
  }
}
