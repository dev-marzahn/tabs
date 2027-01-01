package dev.marzahn.tabs.logic.test

import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.time.Clock
import kotlin.time.Instant

internal class FakeClock(var current: Instant) : Clock {
  override fun now(): Instant = current
}

internal class FakeReminderScheduler(
  override var exactAlarmsAllowed: Boolean = true,
) : ReminderScheduler {
  var rescheduleCount: Int = 0
    private set
  var failure: Exception? = null

  override suspend fun reschedule() {
    currentCoroutineContext().ensureActive()
    rescheduleCount += 1
    failure?.let { throw it }
  }
}
