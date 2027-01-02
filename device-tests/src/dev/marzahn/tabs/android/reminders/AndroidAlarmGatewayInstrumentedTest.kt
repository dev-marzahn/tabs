package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.grantExactAlarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidAlarmGatewayInstrumentedTest {
  @Test
  fun cancelUsesFlagNoCreateAndLeavesNoPendingIntentWhenUnscheduled() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val gateway = AndroidAlarmGateway(context)
    gateway.cancel()
    assertNull(ReminderIntents.existingAlarmPendingIntent(context))

    gateway.cancel()

    assertNull(ReminderIntents.existingAlarmPendingIntent(context))
  }

  @Test
  fun scheduleSetsAlarmClockWithShowIntentAndCancelClearsIt() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))
    val gateway = AndroidAlarmGateway(context)
    if (!gateway.exactAlarmsAllowed) {
      grantExactAlarms(context)
    }
    assertTrue(gateway.exactAlarmsAllowed)

    val triggerAtMillis =
      ((System.currentTimeMillis() / MILLIS_PER_MINUTE) + FUTURE_OFFSET_MINUTES) * MILLIS_PER_MINUTE
    try {
      gateway.schedule(triggerAtMillis)

      assertNotNull(ReminderIntents.existingAlarmPendingIntent(context))
      val nextAlarm = alarmManager.nextAlarmClock
      assertNotNull(nextAlarm)
      assertEquals(triggerAtMillis, nextAlarm?.triggerTime)
      assertNotNull(nextAlarm?.showIntent)

      gateway.cancel()

      assertNull(ReminderIntents.existingAlarmPendingIntent(context))
      assertTrue(alarmManager.nextAlarmClock?.triggerTime != triggerAtMillis)
    } finally {
      gateway.cancel()
    }
  }

  private companion object {
    const val MILLIS_PER_MINUTE = 60_000L
    const val FUTURE_OFFSET_MINUTES = 60L
  }
}
