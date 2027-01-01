package dev.marzahn.tabs.ui.medications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.MedicationWithActiveSchedule
import dev.marzahn.tabs.logic.repository.RestoreMedicationResult
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.common.MedicationNameComparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Suppress("LongParameterList")
class MedicationsViewModel(
  private val medicationRepository: MedicationRepository,
  stockRepository: StockRepository,
  lowStocks: LowStocks,
  private val doses: Doses,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
  private val restoringIds = MutableStateFlow<Set<Long>>(emptySet())
  private val noticeQueue = MutableStateFlow<List<RestoreNotice>>(emptyList())
  private val isInFront = MutableStateFlow(true)

  val uiState: StateFlow<MedicationsUiState> = combine(
    medicationRepository.medicationsWithActiveSchedules,
    stockRepository.observeLevelsByMedication(),
    lowStocks.observeLastKnownIds(),
    restoringIds,
    ::buildContentState,
  )
    .combine(isInFront, ::Pair)
    .scan<_, MedicationsUiState>(MedicationsUiState.Loading) { shown, (latest, isInFront) ->
      if (isInFront) latest else latest.withArchivedStillAt(shown)
    }
    .catch { emit(MedicationsUiState.Error) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, MedicationsUiState.Loading)

  val restoreNotice: StateFlow<RestoreNotice?> = noticeQueue
    .map { it.firstOrNull() }
    .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  private var nextNoticeId: Long = 0L

  fun showInFront(isInFront: Boolean) {
    this.isInFront.value = isInFront
  }

  fun restore(medication: Medication) {
    val previous = restoringIds.getAndUpdate { it + medication.id }
    if (medication.id in previous) return
    viewModelScope.launch {
      val outcome = restoreOutcome(medication.id)
      enqueueNotice(medication, outcome, currentDate())
      restoringIds.update { it - medication.id }
    }
  }

  suspend fun retryReminderScheduling(medicationId: Long): Boolean {
    if (!reminderScheduler.tryReschedule()) return false
    val resolved = nextDoseOutcome(medicationId)
    val today = currentDate()
    noticeQueue.update { queue ->
      queue.map { notice ->
        if (notice.medicationId == medicationId && notice.outcome == RestoreOutcome.ReminderFailed) {
          notice.copy(outcome = resolved, noticeDate = today)
        } else {
          notice
        }
      }
    }
    return true
  }

  fun dismissRestoreNotice(noticeId: Long) {
    noticeQueue.update { queue -> queue.filterNot { it.id == noticeId } }
  }

  private suspend fun restoreOutcome(medicationId: Long): RestoreOutcome = outcomeOr(RestoreOutcome.RestoreFailed) {
    when (val result = medicationRepository.restore(medicationId)) {
      RestoreMedicationResult.MissingSchedule -> RestoreOutcome.RestoreFailed
      is RestoreMedicationResult.AsNeeded -> RestoreOutcome.AsNeeded
      is RestoreMedicationResult.Scheduled -> scheduledOutcome(result)
    }
  }

  private suspend fun scheduledOutcome(result: RestoreMedicationResult.Scheduled): RestoreOutcome {
    val endDate = result.schedule.endDate
    return when {
      endDate != null && endDate < currentDate() -> RestoreOutcome.ScheduleEnded
      !result.reminderScheduled -> RestoreOutcome.ReminderFailed
      else -> nextDoseOutcome(result.medication.id)
    }
  }

  private suspend fun nextDoseOutcome(medicationId: Long): RestoreOutcome =
    outcomeOr(RestoreOutcome.NextDoseUnavailable) {
      doses.nextDoseFor(medicationId)?.let { RestoreOutcome.Scheduled(it.scheduledAt) } ?: RestoreOutcome.ScheduleEnded
    }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun outcomeOr(failure: RestoreOutcome, decide: suspend () -> RestoreOutcome): RestoreOutcome = try {
    decide()
  } catch (cancellation: CancellationException) {
    throw cancellation
  } catch (_: Exception) {
    failure
  }

  private fun enqueueNotice(
    medication: Medication,
    outcome: RestoreOutcome,
    noticeDate: LocalDate,
  ) {
    nextNoticeId += 1
    val notice = RestoreNotice(
      id = nextNoticeId,
      medicationId = medication.id,
      medicationName = medication.name,
      outcome = outcome,
      noticeDate = noticeDate,
    )
    noticeQueue.update { it + notice }
  }

  private fun currentDate(): LocalDate =
    clock.now().toLocalDateTime(timeZoneProvider.current()).date

  private fun buildContentState(
    medications: List<MedicationWithActiveSchedule>,
    stockLevels: Map<Long, StockLevel>,
    lowStockIds: Set<Long>,
    restoring: Set<Long>,
  ): MedicationsUiState {
    val timeZone = timeZoneProvider.current()
    val sortedMedications = medications.sortedWith(compareBy(MedicationNameComparator) { it.medication })
    val active = mutableListOf<ActiveMedicationItem>()
    val archived = mutableListOf<ArchivedMedicationItem>()

    for ((medication, activeSchedule) in sortedMedications) {
      val archivedAt = medication.archivedAt
      if (archivedAt == null) {
        val schedule = if (medication.isAsNeeded) {
          ActiveMedicationSchedule.AsNeeded
        } else {
          ActiveMedicationSchedule.Scheduled(checkNotNull(activeSchedule))
        }
        active += ActiveMedicationItem(medication, schedule, stockLevels[medication.id], medication.id in lowStockIds)
      } else {
        archived += ArchivedMedicationItem(
          medication = medication,
          archivedDate = archivedAt.toLocalDateTime(timeZone).date,
          stockLevel = stockLevels[medication.id],
        )
      }
    }

    return MedicationsUiState.Content(
      active = active,
      archived = archived,
      restoringIds = restoring,
    )
  }
}

private val LowStockRetryDelay = 1.minutes

private fun LowStocks.observeLastKnownIds(): Flow<Set<Long>> = flow {
  var lastKnown = emptySet<Long>()
  emitAll(
    observe()
      .map { all -> all.mapTo(mutableSetOf()) { it.medication.id } }
      .onEach { lastKnown = it }
      .retryWhen { _, _ ->
        emit(lastKnown)
        delay(LowStockRetryDelay)
        true
      },
  )
}
