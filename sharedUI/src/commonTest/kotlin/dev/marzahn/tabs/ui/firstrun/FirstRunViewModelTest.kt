package dev.marzahn.tabs.ui.firstrun

import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstRunViewModelTest {

  @Test
  fun api26To30ShowsOnlyWelcomeWithoutDotsAndCompletesOnStart() {
    val permissions = FakeReminderPermissions(
      ReminderPermissionState(
        notificationsRequired = false,
        notificationsGranted = true,
        exactAlarmsRequired = false,
        exactAlarmsGranted = true,
      ),
    )
    val storage = FakeFirstRunStorage()
    val viewModel = createViewModel(permissions, storage)

    val initial = viewModel.uiState.value
    assertEquals(FirstRunPageState.Welcome, initial.currentPage)
    assertEquals(1, initial.pageCount)
    assertFalse(initial.showPageDots)
    assertFalse(initial.canGoBack)
    assertFalse(initial.completed)

    viewModel.onPrimaryAction()

    assertTrue(viewModel.uiState.value.completed)
    assertTrue(storage.completed)
  }

  @Test
  fun api31To32ShowsWelcomeAndExactAlarmsPages() {
    val permissions = FakeReminderPermissions(
      ReminderPermissionState(
        notificationsRequired = false,
        notificationsGranted = true,
        exactAlarmsRequired = true,
        exactAlarmsGranted = false,
      ),
    )
    val viewModel = createViewModel(permissions)

    val initial = viewModel.uiState.value
    assertEquals(2, initial.pageCount)
    assertTrue(initial.showPageDots)

    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)
  }

  @Test
  fun api33PlusShowsAllThreePagesWhenNeitherGranted() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)

    val initial = viewModel.uiState.value
    assertEquals(3, initial.pageCount)
    assertTrue(initial.showPageDots)
  }

  @Test
  fun skipsAlreadyGrantedPermissionPages() {
    val permissions = FakeReminderPermissions(
      ReminderPermissionState(
        notificationsRequired = true,
        notificationsGranted = true,
        exactAlarmsRequired = true,
        exactAlarmsGranted = false,
      ),
    )
    val viewModel = createViewModel(permissions)

    assertEquals(2, viewModel.uiState.value.pageCount)
    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)
  }

  @Test
  fun hidesDotsWhenAllRequiredPermissionsAlreadyGranted() {
    val permissions = FakeReminderPermissions(
      ReminderPermissionState(
        notificationsRequired = true,
        notificationsGranted = true,
        exactAlarmsRequired = true,
        exactAlarmsGranted = true,
      ),
    )
    val viewModel = createViewModel(permissions)

    assertEquals(1, viewModel.uiState.value.pageCount)
    assertFalse(viewModel.uiState.value.showPageDots)
  }

  @Test
  fun grantingNotificationsAdvancesToExactAlarms() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied(), nextNotificationResult = true)
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.Notifications(denied = false), viewModel.uiState.value.currentPage)

    viewModel.onPrimaryAction()

    assertEquals(1, permissions.requestNotificationsCalls)
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)
  }

  @Test
  fun denyingNotificationsDialogShowsNoticeAndContinueAdvances() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied(), nextNotificationResult = false)
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onPrimaryAction()

    assertEquals(1, permissions.requestNotificationsCalls)
    assertEquals(FirstRunPageState.Notifications(denied = true), viewModel.uiState.value.currentPage)

    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)
  }

  @Test
  fun notificationsNotNowShowsNoticeAndOpenSettingsDelegates() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onSecondaryAction()

    assertEquals(FirstRunPageState.Notifications(denied = true), viewModel.uiState.value.currentPage)
    viewModel.onSecondaryAction()
    assertEquals(1, permissions.openNotificationSettingsCalls)

    permissions.state = permissions.state.copy(notificationsGranted = true)
    viewModel.onResume()

    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)
  }

  @Test
  fun onResumeOnNotificationsWhileStillDeniedKeepsDeniedNotice() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onSecondaryAction()
    viewModel.onResume()

    assertEquals(FirstRunPageState.Notifications(denied = true), viewModel.uiState.value.currentPage)
    assertFalse(viewModel.uiState.value.completed)
  }

  @Test
  fun lateNotificationPermissionResultDeliversWithoutStoredCallback() {
    val permissions = FakeReminderPermissions(
      bothRequiredAndDenied(),
      deliverNotificationImmediately = false,
    )
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.Notifications(denied = false), viewModel.uiState.value.currentPage)

    permissions.deliverNotificationResult(false)
    assertEquals(FirstRunPageState.Notifications(denied = true), viewModel.uiState.value.currentPage)
  }

  @Test
  fun droppedNotificationPermissionResultShowsDeniedNoticeOnResume() {
    val savedStateHandle = SavedStateHandle()
    val permissions = FakeReminderPermissions(
      bothRequiredAndDenied(),
      deliverNotificationImmediately = false,
    )
    val initialViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    initialViewModel.onPrimaryAction()
    initialViewModel.onPrimaryAction()

    val restoredViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)
    restoredViewModel.onResume()

    assertEquals(FirstRunPageState.Notifications(denied = true), restoredViewModel.uiState.value.currentPage)
  }

  @Test
  fun exactAlarmsGrantedOnResumeCompletesFirstRun() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val storage = FakeFirstRunStorage()
    val viewModel = createViewModel(permissions, storage)

    viewModel.onPrimaryAction()
    viewModel.onSecondaryAction()
    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)

    viewModel.onPrimaryAction()
    assertEquals(1, permissions.openExactAlarmSettingsCalls)

    permissions.state = permissions.state.copy(exactAlarmsGranted = true)
    viewModel.onResume()

    assertTrue(viewModel.uiState.value.completed)
    assertTrue(storage.completed)
  }

  @Test
  fun returningFromExactAlarmSettingsWithoutGrantingShowsNoticeAfterProcessKill() {
    val savedStateHandle = SavedStateHandle()
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val storage = FakeFirstRunStorage()
    val initialViewModel = createViewModel(permissions, storage, savedStateHandle)

    initialViewModel.onPrimaryAction()
    initialViewModel.onSecondaryAction()
    initialViewModel.onPrimaryAction()
    initialViewModel.onPrimaryAction()

    val restoredViewModel = createViewModel(permissions, storage, savedStateHandle)
    restoredViewModel.onResume()

    assertEquals(FirstRunPageState.ExactAlarms(denied = true), restoredViewModel.uiState.value.currentPage)
    assertFalse(restoredViewModel.uiState.value.completed)

    restoredViewModel.onPrimaryAction()
    assertTrue(restoredViewModel.uiState.value.completed)
    assertTrue(storage.completed)
  }

  @Test
  fun exactAlarmsNotNowShowsNotice() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onSecondaryAction()
    viewModel.onPrimaryAction()
    viewModel.onSecondaryAction()

    assertEquals(FirstRunPageState.ExactAlarms(denied = true), viewModel.uiState.value.currentPage)
    assertFalse(viewModel.uiState.value.completed)
  }

  @Test
  fun backMovesToPreviousPageAndCannotGoBackFromFirstPage() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions)

    assertFalse(viewModel.uiState.value.canGoBack)
    viewModel.onBack()
    assertEquals(FirstRunPageState.Welcome, viewModel.uiState.value.currentPage)

    viewModel.onPrimaryAction()
    assertTrue(viewModel.uiState.value.canGoBack)
    assertEquals(FirstRunPageState.Notifications(denied = false), viewModel.uiState.value.currentPage)

    viewModel.onSecondaryAction()
    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)

    viewModel.onBack()
    assertEquals(FirstRunPageState.Notifications(denied = true), viewModel.uiState.value.currentPage)

    viewModel.onBack()
    assertEquals(FirstRunPageState.Welcome, viewModel.uiState.value.currentPage)
    assertFalse(viewModel.uiState.value.canGoBack)
  }

  @Test
  fun backAfterGrantingNotificationsSkipsNotificationsPage() {
    val permissions = FakeReminderPermissions(bothRequiredAndDenied(), nextNotificationResult = true)
    val viewModel = createViewModel(permissions)

    viewModel.onPrimaryAction()
    viewModel.onPrimaryAction()
    assertEquals(FirstRunPageState.ExactAlarms(denied = false), viewModel.uiState.value.currentPage)

    viewModel.onBack()
    assertEquals(FirstRunPageState.Welcome, viewModel.uiState.value.currentPage)
    assertFalse(viewModel.uiState.value.canGoBack)
  }

  @Test
  fun bufferedNotificationPermissionResultDeliversWhenRestoredViewModelAttaches() {
    val savedStateHandle = SavedStateHandle()
    val permissions = FakeReminderPermissions(
      bothRequiredAndDenied(),
      deliverNotificationImmediately = false,
    )
    val initialViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    initialViewModel.onPrimaryAction()
    initialViewModel.onPrimaryAction()
    permissions.setNotificationResultListener(null)
    permissions.deliverNotificationResult(false)

    val restoredViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    assertEquals(FirstRunPageState.Notifications(denied = true), restoredViewModel.uiState.value.currentPage)
  }

  @Test
  fun staleBufferedNotificationResultDoesNotReplayAfterNewRequest() {
    val savedStateHandle = SavedStateHandle()
    val permissions = FakeReminderPermissions(
      bothRequiredAndDenied(),
      deliverNotificationImmediately = false,
    )
    val initialViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    initialViewModel.onPrimaryAction()
    permissions.setNotificationResultListener(null)
    permissions.deliverNotificationResult(false)
    initialViewModel.onPrimaryAction()

    val restoredViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    assertEquals(FirstRunPageState.Notifications(denied = false), restoredViewModel.uiState.value.currentPage)
  }

  @Test
  fun unknownSavedPageKeyFallsBackToWelcomeWithoutCrashing() {
    val savedStateHandle = SavedStateHandle(mapOf("current_page" to "removed_page"))
    val permissions = FakeReminderPermissions(bothRequiredAndDenied())
    val viewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    assertEquals(FirstRunPageState.Welcome, viewModel.uiState.value.currentPage)
    assertEquals(3, viewModel.uiState.value.pageCount)
  }

  @Test
  fun restoringAfterNotificationsGrantedAdvancesToExactAlarmsWithoutMarkingDenied() {
    val savedStateHandle = SavedStateHandle()
    val permissions = FakeReminderPermissions(
      bothRequiredAndDenied(),
      deliverNotificationImmediately = false,
    )
    val initialViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)

    initialViewModel.onPrimaryAction()
    initialViewModel.onPrimaryAction()
    permissions.state = permissions.state.copy(notificationsGranted = true)

    val restoredViewModel = createViewModel(permissions, savedStateHandle = savedStateHandle)
    restoredViewModel.onResume()

    assertEquals(FirstRunPageState.ExactAlarms(denied = false), restoredViewModel.uiState.value.currentPage)
  }

  private fun createViewModel(
    permissions: ReminderPermissions,
    storage: FirstRunStorage = FakeFirstRunStorage(),
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
  ) = FirstRunViewModel(
    savedStateHandle = savedStateHandle,
    reminderPermissions = permissions,
    firstRunStorage = storage,
  )

  private fun bothRequiredAndDenied() = ReminderPermissionState(
    notificationsRequired = true,
    notificationsGranted = false,
    exactAlarmsRequired = true,
    exactAlarmsGranted = false,
  )

  private class FakeReminderPermissions(
    var state: ReminderPermissionState,
    private val nextNotificationResult: Boolean = false,
    private val deliverNotificationImmediately: Boolean = true,
  ) : ReminderPermissions {
    var requestNotificationsCalls: Int = 0
    var openNotificationSettingsCalls: Int = 0
    var openExactAlarmSettingsCalls: Int = 0
    private var notificationListener: ((Boolean) -> Unit)? = null
    private var pendingNotificationResult: Boolean? = null

    override fun currentState(): ReminderPermissionState = state

    override fun requestNotifications() {
      requestNotificationsCalls++
      pendingNotificationResult = null
      if (deliverNotificationImmediately) {
        deliverNotificationResult(nextNotificationResult)
      }
    }

    override fun setNotificationResultListener(listener: ((Boolean) -> Unit)?) {
      notificationListener = listener
      if (listener != null) {
        val pending = pendingNotificationResult
        if (pending != null) {
          pendingNotificationResult = null
          listener(pending)
        }
      }
    }

    fun deliverNotificationResult(granted: Boolean) {
      if (granted) {
        state = state.copy(notificationsGranted = true)
      }
      val activeListener = notificationListener
      if (activeListener != null) {
        activeListener(granted)
      } else {
        pendingNotificationResult = granted
      }
    }

    override fun openNotificationSettings() {
      openNotificationSettingsCalls++
    }

    override fun openExactAlarmSettings() {
      openExactAlarmSettingsCalls++
    }
  }

  private class FakeFirstRunStorage(
    var completed: Boolean = false,
  ) : FirstRunStorage {
    override fun isCompleted(): Boolean = completed

    override fun markCompleted() {
      completed = true
    }
  }
}
