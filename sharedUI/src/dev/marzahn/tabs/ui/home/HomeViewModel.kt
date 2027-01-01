package dev.marzahn.tabs.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.minuteTickerFlow
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

@Suppress("LongParameterList")
class HomeViewModel(
  private val scheduleLoader: HomeScheduleLoader,
  intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val reminderPermissions: ReminderPermissions,
  private val reminderScheduler: ReminderScheduler,
  private val deviceRestoreNotice: DeviceRestoreNotice,
  doseSheetSnooze: DoseSheetSnooze,
  private val restoreFileChooser: RestoreFileChooser,
) : ViewModel() {

  private val refreshSignal = MutableStateFlow(0)
  private var latestTurnOn: Job? = null

  val doseSheet: DoseSheetController = DoseSheetController(
    intakeRepository = intakeRepository,
    snooze = doseSheetSnooze,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
    scope = viewModelScope,
  )

  private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  init {
    combine(
      scheduleLoader.observeMedications(),
      deviceRestoreNotice.backedUpAt,
      combine(minuteTickerFlow(clock), refreshSignal) { _, _ -> },
      doseSheet.sheetCheckedOnEach(refreshSignal),
      doseSheet.writeErrorId,
    ) { medications, backedUpAt, _, sheet, writeErrorId ->
      buildContentState(medications, backedUpAt, sheet, writeErrorId)
    }
      .onEach { state -> _uiState.value = state }
      .catch { _uiState.value = HomeUiState.Error }
      .launchIn(viewModelScope)
  }

  fun onForeground() = refresh()

  fun onTurnOnNotifications() {
    latestTurnOn?.cancel()
    latestTurnOn = viewModelScope.launch {
      if (reminderPermissions.currentState().notificationsRequired) {
        val isGranted = reminderPermissions.requestNotifications()
        if (isGranted) refresh() else reminderPermissions.openNotificationSettings()
      } else {
        reminderPermissions.openNotificationSettings()
      }
    }
  }

  fun onAllowExactAlarms() {
    reminderPermissions.openExactAlarmSettings()
  }

  fun onCloseRestoreNotice() {
    viewModelScope.launch { runCatchingNonCancellation { deviceRestoreNotice.close() } }
  }

  fun chooseFileToRestore() = restoreFileChooser.chooseIn(viewModelScope)

  suspend fun retryReminderScheduling(): Boolean = reminderScheduler.tryReschedule()

  private fun refresh() {
    refreshSignal.update { it + 1 }
  }

  private suspend fun buildContentState(
    medications: HomeMedications,
    backedUpAt: Instant?,
    sheet: CheckedDoseSheet?,
    writeErrorId: Int?,
  ): HomeUiState.Content {
    val now = clock.now()
    val timeZone = timeZoneProvider.current()
    val nowLocal = now.toLocalDateTime(timeZone)
    val today = nowLocal.date
    val notices = currentNotices(restoredDataFrom = backedUpAt?.toLocalDateTime(timeZone))
    val body = scheduleLoader.loadBody(medications, now, timeZone)
    val groups = (body as? HomeBody.Schedule)?.groups.orEmpty()
    val resolvedSheet = if (body is HomeBody.Schedule && sheet != null) {
      sheet.resolveState(groups, nowLocal, timeZone)
    } else {
      null
    }

    return HomeUiState.Content(
      today = today,
      notices = notices,
      body = body,
      doseSheet = resolvedSheet,
      writeErrorId = writeErrorId,
    )
  }

  private fun currentNotices(restoredDataFrom: LocalDateTime?): HomeNotices {
    val state = reminderPermissions.currentState()
    return HomeNotices(
      restoredDataFrom = restoredDataFrom,
      notificationsOff = !state.notificationsGranted,
      exactAlarmsOff = state.exactAlarmsRequired && !state.exactAlarmsGranted,
    )
  }
}
