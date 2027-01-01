package dev.marzahn.tabs.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.minuteTickerFlow
import dev.marzahn.tabs.logic.model.DayLog
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.medicationsOnEveryChange
import dev.marzahn.tabs.ui.common.resolveTakenDateTime
import dev.marzahn.tabs.ui.common.stableKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private const val ADHERENCE_SHORT_DAYS = 7
private const val ADHERENCE_LONG_DAYS = 30

private data class OpenMissedSheet(
  val doseRef: DoseRef,
  val selectedDate: LocalDate? = null,
  val selectedTime: LocalTime? = null,
)

private data class HistorySummary(
  val now: Instant,
  val timeZone: TimeZone,
  val today: LocalDate,
  val earliestDate: LocalDate?,
  val minDate: LocalDate,
  val adherenceItems: List<HistoryAdherenceItem>,
)

private data class HistoryDaySnapshot(
  val summary: HistorySummary,
  val selectedDate: LocalDate,
  val dayGroups: List<HistoryTimeGroup>,
)

@Suppress("TooManyFunctions")
class HistoryViewModel(
  private val history: History,
  medicationRepository: MedicationRepository,
  scheduleRepository: ScheduleRepository,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {

  private val selectedTab = MutableStateFlow(HistoryTab.ByDay)
  private val requestedDate = MutableStateFlow<LocalDate?>(null)
  private val openSheet = MutableStateFlow<OpenMissedSheet?>(null)
  private val writeErrorId = MutableStateFlow<Int?>(null)
  private val refreshSignal = MutableStateFlow(0)

  private val _uiState = MutableStateFlow<HistoryUiState>(HistoryUiState.Loading)
  val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

  init {
    val dataChanges = combine(
      medicationsOnEveryChange(medicationRepository, scheduleRepository, intakeRepository),
      minuteTickerFlow(clock),
      refreshSignal,
    ) { _, _, _ -> Unit }

    val summaryFlow = dataChanges.map {
      loadSummary(history, clock, timeZoneProvider)
    }

    val daySnapshotFlow = combine(summaryFlow, requestedDate) { summary, requested ->
      loadDaySnapshot(history, summary, requested)
    }

    combine(daySnapshotFlow, selectedTab, openSheet, writeErrorId) { snapshot, tab, sheet, errorId ->
      assembleContentState(
        snapshot = snapshot,
        selectedTab = tab,
        openSheet = sheet,
        writeErrorId = errorId,
      )
    }
      .onEach { state -> _uiState.value = state }
      .catch { _uiState.value = HistoryUiState.Error }
      .launchIn(viewModelScope)
  }

  fun onForeground() {
    refreshSignal.update { it + 1 }
  }

  fun selectTab(tab: HistoryTab) {
    selectedTab.value = tab
  }

  fun selectDate(date: LocalDate) {
    requestedDate.value = date
    openSheet.value = null
  }

  fun stepDay(deltaDays: Int) {
    val content = _uiState.value as? HistoryUiState.Content ?: return
    val lastAskedFor = (requestedDate.value ?: content.today).coerceIn(content.minDate, content.today)
    val date = lastAskedFor.plus(deltaDays, DateTimeUnit.DAY)
    if (date in content.minDate..content.today) selectDate(date)
  }

  fun openMissedSheet(entry: HistoryEntry.ScheduledDose) {
    if (entry.canOpenSheet) {
      openSheet.value = OpenMissedSheet(doseRef = entry.dose.ref)
    }
  }

  fun dismissMissedSheet() {
    openSheet.value = null
  }

  fun selectSheetDate(date: LocalDate) {
    openSheet.update { current -> current?.copy(selectedDate = date) }
  }

  fun selectSheetTime(time: LocalTime) {
    openSheet.update { current -> current?.copy(selectedTime = time) }
  }

  fun clearWriteError() {
    writeErrorId.value = null
  }

  fun markMissedAsTaken() {
    val sheet = (_uiState.value as? HistoryUiState.Content)?.missedSheet as? MissedDoseSheetState.MarkTaken
    if (sheet == null || sheet.isLaterThanNow) return
    val timeZone = timeZoneProvider.current()
    val answeredAt = clock.now()
    val takenAt = if (sheet.isNow) {
      answeredAt
    } else {
      LocalDateTime(sheet.selectedDate, sheet.selectedTime).toInstant(timeZone)
    }
    saveMissedAnswer {
      intakeRepository.recordTakenForDose(
        dose = sheet.dose.ref,
        medicationId = sheet.dose.medication.id,
        amount = sheet.dose.amount,
        takenAt = takenAt,
        timeZone = timeZone,
        recordedAt = answeredAt,
      )
    }
  }

  fun clearMissedAnswer() {
    val sheet = (_uiState.value as? HistoryUiState.Content)
      ?.missedSheet as? MissedDoseSheetState.RecordedAfterMissed
      ?: return
    saveMissedAnswer { intakeRepository.clearForDose(sheet.dose.ref) }
  }

  private fun saveMissedAnswer(write: suspend () -> Unit) {
    viewModelScope.launch {
      try {
        write()
        openSheet.value = null
      } catch (e: CancellationException) {
        throw e
      } catch (_: Throwable) {
        writeErrorId.update { (it ?: 0) + 1 }
      }
    }
  }
}

private suspend fun loadSummary(
  history: History,
  clock: Clock,
  timeZoneProvider: TimeZoneProvider,
): HistorySummary {
  val now = clock.now()
  val timeZone = timeZoneProvider.current()
  val today = now.toLocalDateTime(timeZone).date
  val earliest = history.earliestDate(timeZone)
  val minDate = if (earliest != null && earliest < today) earliest else today
  val adherenceItems = history
    .adherenceWindows(ADHERENCE_SHORT_DAYS, ADHERENCE_LONG_DAYS, now, timeZone)
    .map { pair ->
      HistoryAdherenceItem(
        medication = pair.medication,
        last7Days = pair.shortWindow,
        last30Days = pair.longWindow,
      )
    }
  return HistorySummary(
    now = now,
    timeZone = timeZone,
    today = today,
    earliestDate = earliest,
    minDate = minDate,
    adherenceItems = adherenceItems,
  )
}

private suspend fun loadDaySnapshot(
  history: History,
  summary: HistorySummary,
  requestedDate: LocalDate?,
): HistoryDaySnapshot {
  val activeDate = (requestedDate ?: summary.today).coerceIn(summary.minDate, summary.today)
  val dayLog = history.dayLog(activeDate, summary.timeZone)
  val dayGroups = buildTimeGroups(dayLog, summary.now, summary.timeZone)
  return HistoryDaySnapshot(
    summary = summary,
    selectedDate = activeDate,
    dayGroups = dayGroups,
  )
}

private fun assembleContentState(
  snapshot: HistoryDaySnapshot,
  selectedTab: HistoryTab,
  openSheet: OpenMissedSheet?,
  writeErrorId: Int?,
): HistoryUiState.Content {
  val summary = snapshot.summary
  val resolvedSheet = openSheet?.let { sheet ->
    resolveMissedSheet(sheet, snapshot.dayGroups, summary.now, summary.today, summary.timeZone)
  }
  return HistoryUiState.Content(
    selectedTab = selectedTab,
    today = summary.today,
    selectedDate = snapshot.selectedDate,
    earliestDate = summary.earliestDate,
    minDate = summary.minDate,
    canGoPrevious = snapshot.selectedDate > summary.minDate,
    canGoNext = snapshot.selectedDate < summary.today,
    dayGroups = snapshot.dayGroups,
    adherenceItems = summary.adherenceItems,
    missedSheet = resolvedSheet,
    writeErrorId = writeErrorId,
  )
}

private fun buildTimeGroups(
  dayLog: DayLog,
  now: Instant,
  timeZone: TimeZone,
): List<HistoryTimeGroup> {
  val dosesByMinute = linkedMapOf<LocalTime, MutableList<HistoryEntry>>()
  for (status in dayLog.doses) {
    val fireTime = status.dose.fireAt.toLocalDateTime(timeZone).time
    val minute = LocalTime(fireTime.hour, fireTime.minute)
    val state = when (val doseState = status.stateAt(now)) {
      DoseState.Due -> DoseDisplayState.Due
      DoseState.Upcoming -> DoseDisplayState.Coming
      DoseState.Missed -> DoseDisplayState.Missed
      is DoseState.Skipped -> DoseDisplayState.Skipped
      is DoseState.Taken -> DoseDisplayState.Taken(
        takenAt = doseState.intake.takenAt.toLocalDateTime(timeZone),
        recordedAfterMissed = doseState.intake.recordedAt >= status.dose.missedAt,
      )
    }
    val canOpenSheet = state == DoseDisplayState.Missed ||
      (state is DoseDisplayState.Taken && state.recordedAfterMissed)
    dosesByMinute.getOrPut(minute) { mutableListOf() }.add(
      HistoryEntry.ScheduledDose(
        key = "dose:${status.dose.ref.stableKey}",
        dose = status.dose,
        state = state,
        canOpenSheet = canOpenSheet,
      ),
    )
  }
  for (unscheduled in dayLog.unscheduledIntakes) {
    val takenAtLocal = unscheduled.intake.takenAt.toLocalDateTime(timeZone)
    val minute = LocalTime(takenAtLocal.hour, takenAtLocal.minute)
    dosesByMinute.getOrPut(minute) { mutableListOf() }.add(
      HistoryEntry.Unscheduled(
        key = "unscheduled:${unscheduled.intake.id}",
        medication = unscheduled.medication,
        amount = unscheduled.intake.amount,
        takenAt = takenAtLocal,
      ),
    )
  }

  return dosesByMinute.entries
    .sortedBy { it.key }
    .map { (time, entries) ->
      HistoryTimeGroup(
        key = "group:$time",
        time = time,
        hasDueDose = entries.any { it is HistoryEntry.ScheduledDose && it.state == DoseDisplayState.Due },
        entries = entries,
      )
    }
}

private fun resolveMissedSheet(
  sheet: OpenMissedSheet,
  groups: List<HistoryTimeGroup>,
  now: Instant,
  today: LocalDate,
  timeZone: TimeZone,
): MissedDoseSheetState? {
  val entry = groups
    .asSequence()
    .flatMap { it.entries.asSequence() }
    .filterIsInstance<HistoryEntry.ScheduledDose>()
    .firstOrNull { it.dose.ref == sheet.doseRef && it.canOpenSheet }
    ?: return null

  val doseDate = entry.dose.fireAt.toLocalDateTime(timeZone).date
  val isToday = doseDate == today

  return when (val state = entry.state) {
    DoseDisplayState.Missed -> {
      val defaultDate = if (isToday) today else doseDate
      val defaultTime = if (isToday) null else entry.dose.scheduledAt.time
      val chosenDate = (sheet.selectedDate ?: defaultDate).coerceIn(doseDate, today)
      val chosenTime = sheet.selectedTime ?: defaultTime
      val resolved = resolveTakenDateTime(
        now = now,
        timeZone = timeZone,
        selectedDate = chosenDate,
        selectedTime = chosenTime,
      )
      MissedDoseSheetState.MarkTaken(
        dose = entry.dose,
        doseDate = doseDate,
        isToday = isToday,
        selectedDate = resolved.dateTime.date,
        selectedTime = resolved.dateTime.time,
        isNow = resolved.isNow,
        isLaterThanNow = resolved.isLaterThanNow,
      )
    }
    is DoseDisplayState.Taken -> MissedDoseSheetState.RecordedAfterMissed(
      dose = entry.dose,
      doseDate = doseDate,
      isToday = isToday,
      takenAt = state.takenAt,
    )
    else -> null
  }
}
