package dev.marzahn.tabs.ui.firstrun

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FirstRunPageState {
  data object Welcome : FirstRunPageState
  data class Notifications(val denied: Boolean) : FirstRunPageState
  data class ExactAlarms(val denied: Boolean) : FirstRunPageState
}

data class FirstRunUiState(
  val currentPage: FirstRunPageState,
  val currentIndex: Int,
  val pageCount: Int,
  val completed: Boolean = false,
) {
  val showPageDots: Boolean
    get() = pageCount > 1

  val canGoBack: Boolean
    get() = currentIndex > 0
}

class FirstRunViewModel(
  savedStateHandle: SavedStateHandle,
  private val reminderPermissions: ReminderPermissions,
  private val firstRunStorage: FirstRunStorage,
) : ViewModel() {

  private val savedState = FirstRunSavedState(savedStateHandle)
  private var state: FirstRunState = savedState.restore(reminderPermissions.currentState())

  private val _uiState = MutableStateFlow(state.toUiState())
  val uiState: StateFlow<FirstRunUiState> = _uiState.asStateFlow()

  init {
    if (state.completed) {
      firstRunStorage.markCompleted()
    }
    savedState.save(state)
    reminderPermissions.setNotificationResultListener(::onNotificationPermissionResult)
  }

  override fun onCleared() {
    reminderPermissions.setNotificationResultListener(null)
  }

  fun onPrimaryAction() {
    when (val page = state.currentPage) {
      FirstRunPageState.Welcome -> advance()
      is FirstRunPageState.Notifications -> if (page.denied) {
        advance()
      } else {
        updateState { copy(awaitingReturn = true) }
        reminderPermissions.requestNotifications()
      }
      is FirstRunPageState.ExactAlarms -> if (page.denied) {
        advance()
      } else {
        updateState { copy(awaitingReturn = true) }
        reminderPermissions.openExactAlarmSettings()
      }
    }
  }

  fun onSecondaryAction() {
    when (val page = state.currentPage) {
      FirstRunPageState.Welcome -> Unit
      is FirstRunPageState.Notifications -> if (page.denied) {
        reminderPermissions.openNotificationSettings()
      } else {
        markCurrentPageDenied()
      }
      is FirstRunPageState.ExactAlarms -> if (page.denied) {
        updateState { copy(awaitingReturn = true) }
        reminderPermissions.openExactAlarmSettings()
      } else {
        markCurrentPageDenied()
      }
    }
  }

  fun onBack() {
    val permissions = reminderPermissions.currentState()
    var previousIndex = state.currentIndex - 1
    while (previousIndex > 0 && state.pages[previousIndex].isSatisfied(permissions)) {
      previousIndex--
    }
    if (previousIndex < 0) return
    updateState { copy(currentIndex = previousIndex, awaitingReturn = false) }
  }

  fun onResume() {
    if (state.completed) return
    val page = state.currentPage
    if (page is FirstRunPageState.Welcome) return
    if (page.isSatisfied(reminderPermissions.currentState())) {
      updateState { copy(awaitingReturn = false).withCurrentPageDenied(false) }
      advance()
    } else if (state.awaitingReturn) {
      markCurrentPageDenied()
    }
  }

  private fun onNotificationPermissionResult(granted: Boolean) {
    if (state.completed || state.currentPage !is FirstRunPageState.Notifications) return
    if (granted) {
      updateState { copy(awaitingReturn = false).withCurrentPageDenied(false) }
      advance()
    } else {
      markCurrentPageDenied()
    }
  }

  private fun markCurrentPageDenied() {
    updateState { copy(awaitingReturn = false).withCurrentPageDenied(true) }
  }

  private fun advance() {
    val permissions = reminderPermissions.currentState()
    var nextIndex = state.currentIndex + 1
    while (nextIndex < state.pages.size && state.pages[nextIndex].isSatisfied(permissions)) {
      nextIndex++
    }
    if (nextIndex < state.pages.size) {
      updateState { copy(currentIndex = nextIndex, awaitingReturn = false) }
    } else {
      firstRunStorage.markCompleted()
      updateState { copy(awaitingReturn = false, completed = true) }
    }
  }

  private fun updateState(transform: FirstRunState.() -> FirstRunState) {
    state = state.transform()
    savedState.save(state)
    _uiState.value = state.toUiState()
  }
}

private data class FirstRunState(
  val pages: List<FirstRunPageState>,
  val currentIndex: Int = 0,
  val awaitingReturn: Boolean = false,
  val completed: Boolean = false,
) {
  val currentPage: FirstRunPageState
    get() = pages[currentIndex]

  fun withCurrentPageDenied(denied: Boolean): FirstRunState = copy(
    pages = pages.mapIndexed { index, page ->
      if (index == currentIndex) page.withDenied(denied) else page
    },
  )

  fun toUiState(): FirstRunUiState = FirstRunUiState(
    currentPage = currentPage,
    currentIndex = currentIndex,
    pageCount = pages.size,
    completed = completed,
  )
}

private class FirstRunSavedState(
  private val handle: SavedStateHandle,
) {
  fun restore(permissions: ReminderPermissionState): FirstRunState {
    val notificationsDenied = handle[KEY_NOTIFICATIONS_DENIED] ?: false
    val exactAlarmsDenied = handle[KEY_EXACT_ALARMS_DENIED] ?: false
    val awaitingReturn = handle[KEY_AWAITING_RETURN] ?: false
    val completed = handle[KEY_COMPLETED] ?: false
    val pages = buildPages(permissions, notificationsDenied, exactAlarmsDenied)
    val savedKey = handle.get<String>(KEY_CURRENT_PAGE)
    val restoredIndex = if (savedKey != null) pages.indexOfFirst { it.storageKey == savedKey } else -1

    return when {
      restoredIndex >= 0 -> FirstRunState(
        pages = pages,
        currentIndex = restoredIndex,
        awaitingReturn = awaitingReturn,
        completed = completed,
      )
      savedKey == PAGE_KEY_NOTIFICATIONS -> {
        val exactAlarmsIndex = pages.indexOfFirst { it is FirstRunPageState.ExactAlarms }
        if (exactAlarmsIndex >= 0) {
          FirstRunState(pages = pages, currentIndex = exactAlarmsIndex, completed = completed)
        } else {
          FirstRunState(pages = pages, currentIndex = pages.lastIndex, completed = true)
        }
      }
      savedKey == PAGE_KEY_EXACT_ALARMS -> FirstRunState(
        pages = pages,
        currentIndex = pages.lastIndex,
        completed = true,
      )
      else -> FirstRunState(pages = pages, completed = completed)
    }
  }

  fun save(state: FirstRunState) {
    handle[KEY_CURRENT_PAGE] = state.currentPage.storageKey
    handle[KEY_AWAITING_RETURN] = state.awaitingReturn
    handle[KEY_NOTIFICATIONS_DENIED] = state.pages.any { it is FirstRunPageState.Notifications && it.denied }
    handle[KEY_EXACT_ALARMS_DENIED] = state.pages.any { it is FirstRunPageState.ExactAlarms && it.denied }
    handle[KEY_COMPLETED] = state.completed
  }

  private companion object {
    const val KEY_CURRENT_PAGE = "current_page"
    const val KEY_AWAITING_RETURN = "awaiting_return"
    const val KEY_NOTIFICATIONS_DENIED = "notifications_denied"
    const val KEY_EXACT_ALARMS_DENIED = "exact_alarms_denied"
    const val KEY_COMPLETED = "completed"
    const val PAGE_KEY_WELCOME = "welcome"
    const val PAGE_KEY_NOTIFICATIONS = "notifications"
    const val PAGE_KEY_EXACT_ALARMS = "exact_alarms"

    val FirstRunPageState.storageKey: String
      get() = when (this) {
        FirstRunPageState.Welcome -> PAGE_KEY_WELCOME
        is FirstRunPageState.Notifications -> PAGE_KEY_NOTIFICATIONS
        is FirstRunPageState.ExactAlarms -> PAGE_KEY_EXACT_ALARMS
      }
  }
}

private fun buildPages(
  permissions: ReminderPermissionState,
  notificationsDenied: Boolean,
  exactAlarmsDenied: Boolean,
): List<FirstRunPageState> = buildList {
  add(FirstRunPageState.Welcome)
  if (permissions.notificationsRequired && !permissions.notificationsGranted) {
    add(FirstRunPageState.Notifications(denied = notificationsDenied))
  }
  if (permissions.exactAlarmsRequired && !permissions.exactAlarmsGranted) {
    add(FirstRunPageState.ExactAlarms(denied = exactAlarmsDenied))
  }
}

private fun FirstRunPageState.withDenied(denied: Boolean): FirstRunPageState = when (this) {
  FirstRunPageState.Welcome -> this
  is FirstRunPageState.Notifications -> copy(denied = denied)
  is FirstRunPageState.ExactAlarms -> copy(denied = denied)
}

private fun FirstRunPageState.isSatisfied(permissions: ReminderPermissionState): Boolean = when (this) {
  FirstRunPageState.Welcome -> false
  is FirstRunPageState.Notifications -> !permissions.notificationsRequired || permissions.notificationsGranted
  is FirstRunPageState.ExactAlarms -> !permissions.exactAlarmsRequired || permissions.exactAlarmsGranted
}
