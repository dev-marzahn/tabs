package dev.marzahn.tabs.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ReminderIntents.ACTION_ALARM_FIRED) return
    runReminderWork(doneBeforeUnlock = { it.reschedule() }) { it.onAlarmFired() }
  }
}
