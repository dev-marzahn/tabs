package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.content.Context
import android.os.Build

interface ReminderAlarmGateway {
  val exactAlarmsAllowed: Boolean
  fun schedule(triggerAtMillis: Long)
  fun cancel()
}

internal interface AlarmBackend {
  fun canScheduleExactAlarms(): Boolean
  fun setAlarmClock(triggerAtMillis: Long)
  fun setInexactWhileIdle(triggerAtMillis: Long)
  fun cancelExistingAlarm()
}

private class AndroidAlarmBackend(
  private val context: Context,
) : AlarmBackend {
  private val alarmManager: AlarmManager =
    requireNotNull(context.getSystemService(AlarmManager::class.java)) {
      "AlarmManager service unavailable"
    }

  override fun canScheduleExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

  override fun setAlarmClock(triggerAtMillis: Long) {
    val alarmIntent = ReminderIntents.alarmPendingIntent(context, triggerAtMillis)
    val showIntent = ReminderIntents.showAppPendingIntent(context)
    alarmManager.setAlarmClock(
      AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
      alarmIntent,
    )
  }

  override fun setInexactWhileIdle(triggerAtMillis: Long) {
    val alarmIntent = ReminderIntents.alarmPendingIntent(context, triggerAtMillis)
    alarmManager.setAndAllowWhileIdle(
      AlarmManager.RTC_WAKEUP,
      triggerAtMillis,
      alarmIntent,
    )
  }

  override fun cancelExistingAlarm() {
    val alarmIntent = ReminderIntents.existingAlarmPendingIntent(context) ?: return
    alarmManager.cancel(alarmIntent)
    alarmIntent.cancel()
  }
}

class AndroidAlarmGateway internal constructor(
  private val backend: AlarmBackend,
  private val sdkInt: Int,
) : ReminderAlarmGateway {
  constructor(context: Context) : this(
    backend = AndroidAlarmBackend(context),
    sdkInt = Build.VERSION.SDK_INT,
  )

  override val exactAlarmsAllowed: Boolean
    get() = sdkInt < Build.VERSION_CODES.S || backend.canScheduleExactAlarms()

  override fun schedule(triggerAtMillis: Long) {
    if (exactAlarmsAllowed) {
      try {
        backend.setAlarmClock(triggerAtMillis)
      } catch (_: SecurityException) {
        backend.setInexactWhileIdle(triggerAtMillis)
      }
    } else {
      backend.setInexactWhileIdle(triggerAtMillis)
    }
  }

  override fun cancel() {
    backend.cancelExistingAlarm()
  }
}
