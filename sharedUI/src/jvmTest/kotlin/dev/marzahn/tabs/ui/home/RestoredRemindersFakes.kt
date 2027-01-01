package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.backup.RestoreFailure
import dev.marzahn.tabs.logic.backup.RestoreFailures
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal class DeliveryTrackingStateFlow<T>(
  initial: T,
  private val state: MutableStateFlow<T> = MutableStateFlow(initial),
) : MutableStateFlow<T> by state {
  val lastDelivered = MutableStateFlow<T?>(null)

  override suspend fun collect(collector: FlowCollector<T>): Nothing = state.collect { value ->
    collector.emit(value)
    lastDelivered.value = value
  }
}

internal class FakeRestoreFailures : RestoreFailures {
  override val unsaid = MutableStateFlow<RestoreFailure?>(null)

  override suspend fun markAsSaid(failure: RestoreFailure) {
    unsaid.compareAndSet(failure, null)
  }
}

internal class FakePhoneReminders : ReminderReset, ReminderScheduler {
  override val lastRestoreId = 0
  override val restoreWithUnsetReminders = DeliveryTrackingStateFlow<Int?>(null)
  override val exactAlarmsAllowed = true
  var canSetReminders = false

  override suspend fun reschedule() {
    check(canSetReminders)
    restoreWithUnsetReminders.value = null
  }

  override suspend fun resetAfter(
    passedDoses: PassedDoses,
    replaceData: suspend (restoreId: Int) -> Unit,
  ): Boolean = error("Not restored here")
}
