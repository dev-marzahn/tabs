package dev.marzahn.tabs.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

private const val MILLIS_PER_MINUTE = 60_000L

class HomeViewModel(
  private val scheduleLoader: HomeScheduleLoader,
  intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val reminderPermissions: ReminderPermissions,
  private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

  private val refreshSignal = MutableStateFlow(0)

  val doseSheet: DoseSheetController = DoseSheetController(
    intakeRepository = intakeRepository,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
    scope = viewModelScope,
  )

  private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  init {
    combine(
      scheduleLoader.observeMedications(),
      minuteTickerFlow(),
      refreshSignal,
      doseSheet.openSheet,
      doseSheet.writeErrorId,
    ) { medications, _, _, sheet, writeErrorId ->
      buildContentState(medications, sheet, writeErrorId)
    }
      .onEach { state -> _uiState.value = state }
      .catch { _uiState.value = HomeUiState.Error }
      .launchIn(viewModelScope)
  }

  override fun onCleared() {
    reminderPermissions.setNotificationResultListener(null)
  }

  fun onForeground() {
    refreshSignal.update { it + 1 }
  }

  fun onTurnOnNotifications() {
    val state = reminderPermissions.currentState()
    if (state.notificationsRequired) {
      reminderPermissions.setNotificationResultListener { granted ->
        reminderPermissions.setNotificationResultListener(null)
        if (granted) {
          refreshSignal.update { it + 1 }
        } else {
          reminderPermissions.openNotificationSettings()
        }
      }
      reminderPermissions.requestNotifications()
    } else {
      reminderPermissions.openNotificationSettings()
    }
  }

  fun onAllowExactAlarms() {
    reminderPermissions.openExactAlarmSettings()
  }

  suspend fun retryReminderScheduling(): Boolean = reminderScheduler.tryReschedule()

  private fun minuteTickerFlow(): Flow<Unit> = flow {
    emit(Unit)
    while (true) {
      val nowMillis = clock.now().toEpochMilliseconds()
      val remainder = ((nowMillis % MILLIS_PER_MINUTE) + MILLIS_PER_MINUTE) % MILLIS_PER_MINUTE
      val delayMillis = MILLIS_PER_MINUTE - remainder
      delay(delayMillis)
      emit(Unit)
    }
  }

  private suspend fun buildContentState(
    medications: List<Medication>,
    sheet: OpenDoseSheet?,
    writeErrorId: Int?,
  ): HomeUiState.Content {
    val now = clock.now()
    val timeZone = timeZoneProvider.current()
    val nowLocal = now.toLocalDateTime(timeZone)
    val today = nowLocal.date
    val notices = currentNotices()
    val body = scheduleLoader.loadBody(medications, now, timeZone)
    val groups = (body as? HomeBody.Schedule)?.groups.orEmpty()
    val resolvedSheet = if (body is HomeBody.Schedule && sheet != null) {
      doseSheet.resolveState(sheet, groups, nowLocal, timeZone)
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

  private fun currentNotices(): HomeNotices {
    val state = reminderPermissions.currentState()
    return HomeNotices(
      notificationsOff = !state.notificationsGranted,
      exactAlarmsOff = state.exactAlarmsRequired && !state.exactAlarmsGranted,
    )
  }
}
