package dev.marzahn.tabs.android.reminders

import android.os.Build
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidAlarmGatewayTest {
  @Test
  fun usesSetAlarmClockBeforeAndroid12() {
    val backend = RecordingAlarmBackend(exactAllowed = false)
    val gateway = AndroidAlarmGateway(backend = backend, sdkInt = Build.VERSION_CODES.O)

    assertTrue(gateway.exactAlarmsAllowed)
    gateway.schedule(triggerAtMillis = 123_456L)

    assertEquals(listOf(123_456L), backend.alarmClockCalls)
    assertTrue(backend.inexactCalls.isEmpty())
  }

  @Test
  fun usesSetAlarmClockOnAndroid12WhenExactAlarmsAreAllowed() {
    val backend = RecordingAlarmBackend(exactAllowed = true)
    val gateway = AndroidAlarmGateway(backend = backend, sdkInt = Build.VERSION_CODES.S)

    assertTrue(gateway.exactAlarmsAllowed)
    gateway.schedule(triggerAtMillis = 500_000L)

    assertEquals(listOf(500_000L), backend.alarmClockCalls)
    assertTrue(backend.inexactCalls.isEmpty())
  }

  @Test
  fun usesInexactAlarmOnAndroid12WhenExactAlarmsAreDenied() {
    val backend = RecordingAlarmBackend(exactAllowed = false)
    val gateway = AndroidAlarmGateway(backend = backend, sdkInt = Build.VERSION_CODES.S)

    assertFalse(gateway.exactAlarmsAllowed)
    gateway.schedule(triggerAtMillis = 500_000L)

    assertTrue(backend.alarmClockCalls.isEmpty())
    assertEquals(listOf(500_000L), backend.inexactCalls)
  }

  @Test
  fun fallsBackToInexactAlarmWhenSetAlarmClockThrowsSecurityException() {
    val backend = RecordingAlarmBackend(
      exactAllowed = true,
      throwSecurityExceptionOnAlarmClock = true,
    )
    val gateway = AndroidAlarmGateway(backend = backend, sdkInt = Build.VERSION_CODES.S)

    gateway.schedule(triggerAtMillis = 900_000L)

    assertEquals(listOf(900_000L), backend.alarmClockCalls)
    assertEquals(listOf(900_000L), backend.inexactCalls)
  }

  @Test
  fun cancelDelegatesToCancelExistingAlarmWithoutScheduling() {
    val backend = RecordingAlarmBackend(exactAllowed = true)
    val gateway = AndroidAlarmGateway(backend = backend, sdkInt = Build.VERSION_CODES.S)

    gateway.cancel()

    assertEquals(1, backend.cancelExistingCalls)
    assertTrue(backend.alarmClockCalls.isEmpty())
    assertTrue(backend.inexactCalls.isEmpty())
  }

  private class RecordingAlarmBackend(
    private val exactAllowed: Boolean,
    private val throwSecurityExceptionOnAlarmClock: Boolean = false,
  ) : AlarmBackend {
    val alarmClockCalls = mutableListOf<Long>()
    val inexactCalls = mutableListOf<Long>()
    var cancelExistingCalls: Int = 0

    override fun canScheduleExactAlarms(): Boolean = exactAllowed

    override fun setAlarmClock(triggerAtMillis: Long) {
      alarmClockCalls.add(triggerAtMillis)
      if (throwSecurityExceptionOnAlarmClock) {
        throw SecurityException("Exact alarm denied")
      }
    }

    override fun setInexactWhileIdle(triggerAtMillis: Long) {
      inexactCalls.add(triggerAtMillis)
    }

    override fun cancelExistingAlarm() {
      cancelExistingCalls += 1
    }
  }
}
