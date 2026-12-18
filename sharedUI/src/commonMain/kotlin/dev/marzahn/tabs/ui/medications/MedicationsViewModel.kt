package dev.marzahn.tabs.ui.medications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.RestoreMedicationResult
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class MedicationsViewModel(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val doses: Doses,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
  private val restoringIds = MutableStateFlow<Set<Long>>(emptySet())
  private val noticeQueue = MutableStateFlow<List<RestoreNotice>>(emptyList())

  val uiState: StateFlow<MedicationsUiState> = combine(
    medicationRepository.observeAll(),
    scheduleRepository.observeAll(),
    restoringIds,
  ) { medications, schedules, restoring ->
    buildContentState(medications, schedules, restoring)
  }
    .catch { emit(MedicationsUiState.Error) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, MedicationsUiState.Loading)

  val restoreNotice: StateFlow<RestoreNotice?> = noticeQueue
    .map { it.firstOrNull() }
    .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  private var nextNoticeId: Long = 0L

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
    medications: List<Medication>,
    schedules: List<Schedule>,
    restoring: Set<Long>,
  ): MedicationsUiState {
    val timeZone = timeZoneProvider.current()
    val activeSchedulesByMedication = schedules
      .filter { it.isActive }
      .associateBy { it.medicationId }

    val sortedMedications = medications.sortedWith(MedicationNameComparator)
    val active = mutableListOf<ActiveMedicationItem>()
    val archived = mutableListOf<ArchivedMedicationItem>()

    for (medication in sortedMedications) {
      val archivedAt = medication.archivedAt
      if (archivedAt == null) {
        val schedule = if (medication.isAsNeeded) {
          ActiveMedicationSchedule.AsNeeded
        } else {
          val activeSchedule = checkNotNull(activeSchedulesByMedication[medication.id]) {
            "Active scheduled medication ${medication.id} has no active schedule"
          }
          ActiveMedicationSchedule.Scheduled(activeSchedule)
        }
        active += ActiveMedicationItem(medication = medication, schedule = schedule)
      } else {
        archived += ArchivedMedicationItem(
          medication = medication,
          archivedDate = archivedAt.toLocalDateTime(timeZone).date,
        )
      }
    }

    return MedicationsUiState.Content(
      active = active,
      archived = archived,
      restoringIds = restoring,
    )
  }

  private companion object {
    val MedicationNameComparator = compareBy<Medication>(
      { it.name.lowercase() },
      { it.name },
      { it.id },
    )
  }
}
