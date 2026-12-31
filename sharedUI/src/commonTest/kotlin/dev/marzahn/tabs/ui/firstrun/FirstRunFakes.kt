package dev.marzahn.tabs.ui.firstrun

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred

internal fun ViewModelStore.openFirstRun(
  permissions: ReminderPermissions,
  storage: FirstRunStorage = FakeFirstRunStorage(),
  savedStateHandle: SavedStateHandle = SavedStateHandle(),
): FirstRunViewModel {
  val factory = viewModelFactory {
    initializer { FirstRunViewModel(savedStateHandle, permissions, storage) }
  }
  return ViewModelProvider.create(this, factory)[FirstRunViewModel::class]
}

internal fun bothRequiredAndDenied() = ReminderPermissionState(
  notificationsRequired = true,
  notificationsGranted = false,
  exactAlarmsRequired = true,
  exactAlarmsGranted = false,
)

internal fun allGranted() = ReminderPermissionState(
  notificationsRequired = false,
  notificationsGranted = true,
  exactAlarmsRequired = false,
  exactAlarmsGranted = true,
)

internal class FakeReminderPermissions(
  var state: ReminderPermissionState,
  var nextNotificationResult: Boolean? = null,
) : ReminderPermissions {
  var requestNotificationsCalls: Int = 0
  var openNotificationSettingsCalls: Int = 0
  var openExactAlarmSettingsCalls: Int = 0
  private var latestAnswer = CompletableDeferred(false)

  override fun currentState(): ReminderPermissionState = state

  override suspend fun requestNotifications(): Boolean {
    requestNotificationsCalls++
    if (latestAnswer.isCompleted) latestAnswer = CompletableDeferred()
    nextNotificationResult?.let(::deliverNotificationResult)
    return latestAnswer.await()
  }

  fun deliverNotificationResult(granted: Boolean) {
    if (granted) state = state.copy(notificationsGranted = true)
    latestAnswer.complete(granted)
  }

  override fun openNotificationSettings() {
    openNotificationSettingsCalls++
  }

  override fun openExactAlarmSettings() {
    openExactAlarmSettingsCalls++
  }
}

internal class FakeFirstRunStorage(
  var completed: Boolean = false,
) : FirstRunStorage {
  override fun isCompleted(): Boolean = completed

  override fun markCompleted() {
    completed = true
  }
}
