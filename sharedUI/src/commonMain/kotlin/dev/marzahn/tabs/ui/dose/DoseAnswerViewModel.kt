package dev.marzahn.tabs.ui.dose

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.resolveTakenDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

sealed interface DoseItemAnswer {
  data object Unanswered : DoseItemAnswer

  data class Taken(
    val takenAt: LocalTime,
    val amount: Amount,
  ) : DoseItemAnswer

  data object Skipped : DoseItemAnswer
}

data class DoseAnswerItem(
  val doseRef: DoseRef,
  val medicationId: Long,
  val medicationTitle: String,
  val form: MedicationForm,
  val unit: String,
  val scheduledAmount: Amount,
  val effectiveAmount: Amount,
  val answer: DoseItemAnswer,
  val isExpanded: Boolean,
)

sealed interface DoseAnswerContentState {
  data object Loading : DoseAnswerContentState

  data class Active(
    val items: List<DoseAnswerItem>,
    val takenAt: LocalTime,
    val isTakenAtNow: Boolean,
    val showTimePicker: Boolean = false,
    val timePickerError: Boolean = false,
    val editingAmountFor: DoseRef? = null,
    val writeErrorId: Int? = null,
  ) : DoseAnswerContentState {
    val remainingCount: Int
      get() = items.count { it.answer is DoseItemAnswer.Unanswered }
  }

  data object AllAnswered : DoseAnswerContentState

  data object Empty : DoseAnswerContentState

  data object Error : DoseAnswerContentState
}

data class DoseAnswerUiState(
  val dueAt: LocalDateTime,
  val content: DoseAnswerContentState = DoseAnswerContentState.Loading,
)

private sealed interface TakenTimeChoice {
  data object DefaultNow : TakenTimeChoice

  data class Explicit(val dateTime: LocalDateTime) : TakenTimeChoice
}

private data class EffectiveTake(
  val amount: Amount,
  val takenAt: Instant,
)

private sealed interface DoseAnswerInternalState {
  data object Loading : DoseAnswerInternalState

  data object LoadError : DoseAnswerInternalState

  data class Loaded(
    val statuses: List<DoseStatus>,
    val now: Instant,
    val timeZone: TimeZone,
    val selectedTakenTime: TakenTimeChoice = TakenTimeChoice.DefaultNow,
    val showTimePicker: Boolean = false,
    val timePickerError: Boolean = false,
    val editingAmountFor: DoseRef? = null,
    val expandedDoses: Set<DoseRef> = emptySet(),
    val customAmounts: Map<DoseRef, Amount> = emptyMap(),
    val writeErrorId: Int? = null,
    val nextWriteErrorId: Int = 0,
  ) : DoseAnswerInternalState
}

class DoseAnswerViewModel(
  private val dueAt: LocalDateTime,
  private val doses: Doses,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {

  private val actionMutex = Mutex()
  private val internalState = MutableStateFlow<DoseAnswerInternalState>(DoseAnswerInternalState.Loading)

  val uiState: StateFlow<DoseAnswerUiState> = internalState
    .map { it.toUiState(dueAt) }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DoseAnswerUiState(dueAt = dueAt),
    )

  init {
    onResume()
  }

  fun onResume() {
    viewModelScope.launch {
      actionMutex.withLock {
        val timeZone = timeZoneProvider.current()
        val now = clock.now()
        runCatchingNonCancellation {
          doses.statusesAt(dueAt.toInstant(timeZone), timeZone)
        }.onSuccess { statuses ->
          internalState.update { current ->
            when (current) {
              is DoseAnswerInternalState.Loaded -> current.copy(
                statuses = statuses,
                now = now,
                timeZone = timeZone,
              )
              DoseAnswerInternalState.Loading,
              DoseAnswerInternalState.LoadError,
              -> DoseAnswerInternalState.Loaded(
                statuses = statuses,
                now = now,
                timeZone = timeZone,
              )
            }
          }
        }.onFailure {
          internalState.update { current ->
            when (current) {
              is DoseAnswerInternalState.Loaded -> current
              DoseAnswerInternalState.Loading,
              DoseAnswerInternalState.LoadError,
              -> DoseAnswerInternalState.LoadError
            }
          }
        }
      }
    }
  }

  fun onToggleExpanded(doseRef: DoseRef) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      val updated = if (doseRef in state.expandedDoses) {
        state.expandedDoses - doseRef
      } else {
        state.expandedDoses + doseRef
      }
      state.copy(expandedDoses = updated)
    }
  }

  fun onTimePickerChange(open: Boolean) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      state.copy(showTimePicker = open, timePickerError = false)
    }
  }

  fun onConfirmTakenTime(
    hour: Int,
    minute: Int,
  ) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      val now = clock.now()
      val timeZone = timeZoneProvider.current()
      val today = now.toLocalDateTime(timeZone).date
      val resolved = resolveTakenDateTime(
        now = now,
        timeZone = timeZone,
        selectedTime = LocalTime(hour, minute),
        allowYesterdayInference = dueAt.date < today,
      )
      if (resolved.isLaterThanNow) {
        state.copy(timePickerError = true)
      } else {
        state.copy(
          selectedTakenTime = TakenTimeChoice.Explicit(resolved.dateTime),
          showTimePicker = false,
          timePickerError = false,
          now = now,
          timeZone = timeZone,
        )
      }
    }
  }

  fun onEditAmount(doseRef: DoseRef?) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      state.copy(editingAmountFor = doseRef)
    }
  }

  fun onConfirmAmount(
    doseRef: DoseRef,
    amount: Amount,
  ) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      state.copy(
        customAmounts = state.customAmounts + (doseRef to amount),
        editingAmountFor = null,
      )
    }
  }

  fun onDismissWriteError(id: Int) {
    internalState.updateLoadedLocked(viewModelScope, actionMutex) { state ->
      if (state.writeErrorId == id) state.copy(writeErrorId = null) else state
    }
  }

  fun onTake(doseRef: DoseRef) {
    performWrite { state, now, timeZone ->
      val status = state.statuses.firstOrNull { it.dose.ref == doseRef } ?: return@performWrite null
      val effective = state.effectiveTakeFor(status, atNow = now, atTimeZone = timeZone)
      val intake = Intake.Taken.recordedNow(
        clock = clock,
        medicationId = status.dose.medication.id,
        dose = doseRef,
        takenAt = effective.takenAt,
        amount = effective.amount,
      )
      listOf(intakeRepository.record(intake))
    }
  }

  fun onSkip(doseRef: DoseRef) {
    performWrite { state, now, _ ->
      val status = state.statuses.firstOrNull { it.dose.ref == doseRef } ?: return@performWrite null
      val intake = Intake.Skipped(
        medicationId = status.dose.medication.id,
        dose = doseRef,
        skippedAt = now,
      )
      intakeRepository.record(intake)
      listOf(intake)
    }
  }

  fun onTakeAll() {
    performWrite { state, now, timeZone ->
      val unanswered = state.statuses.filter { it.intake == null }
      if (unanswered.isEmpty()) return@performWrite null
      val intakes = unanswered.map { status ->
        val effective = state.effectiveTakeFor(status, atNow = now, atTimeZone = timeZone)
        Intake.Taken.recordedNow(
          clock = clock,
          medicationId = status.dose.medication.id,
          dose = status.dose.ref,
          takenAt = effective.takenAt,
          amount = effective.amount,
        )
      }
      intakeRepository.recordAll(intakes)
    }
  }

  private fun performWrite(
    write: suspend (
      state: DoseAnswerInternalState.Loaded,
      now: Instant,
      timeZone: TimeZone,
    ) -> List<Intake>?,
  ) {
    viewModelScope.launch {
      actionMutex.withLock {
        val current = internalState.value as? DoseAnswerInternalState.Loaded ?: return@withLock
        val timeZone = timeZoneProvider.current()
        val now = clock.now()
        val writeResult = runCatchingNonCancellation { write(current, now, timeZone) }
        if (writeResult.isFailure) {
          internalState.updateLoaded { latest ->
            val nextId = latest.nextWriteErrorId + 1
            latest.copy(nextWriteErrorId = nextId, writeErrorId = nextId)
          }
          return@withLock
        }
        val recordedIntakes = writeResult.getOrNull() ?: return@withLock
        val refreshed = runCatchingNonCancellation {
          doses.statusesAt(dueAt.toInstant(timeZone), timeZone)
        }.getOrNull()
        val recordedByRef = recordedIntakes.mapNotNull { intake ->
          intake.dose?.let { ref -> ref to intake }
        }.toMap()
        internalState.updateLoaded { latest ->
          val nextStatuses = refreshed ?: latest.statuses.map { status ->
            val recorded = recordedByRef[status.dose.ref]
            if (recorded != null) status.copy(intake = recorded) else status
          }
          latest.copy(
            statuses = nextStatuses,
            now = now,
            timeZone = timeZone,
            expandedDoses = latest.expandedDoses - recordedByRef.keys,
            customAmounts = latest.customAmounts - recordedByRef.keys,
          )
        }
      }
    }
  }
}

@Suppress("TooGenericExceptionCaught")
private inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (error: Exception) {
    Result.failure(error)
  }

private fun DoseAnswerInternalState.Loaded.effectiveTakeFor(
  status: DoseStatus,
  atNow: Instant = now,
  atTimeZone: TimeZone = timeZone,
): EffectiveTake {
  val existingTaken = status.intake as? Intake.Taken
  val amount = customAmounts[status.dose.ref] ?: existingTaken?.amount ?: status.dose.amount
  val takenAt = when (val choice = selectedTakenTime) {
    TakenTimeChoice.DefaultNow -> existingTaken?.takenAt ?: atNow
    is TakenTimeChoice.Explicit -> minOf(choice.dateTime.toInstant(atTimeZone), atNow)
  }
  return EffectiveTake(amount = amount, takenAt = takenAt)
}

private fun MutableStateFlow<DoseAnswerInternalState>.updateLoadedLocked(
  scope: CoroutineScope,
  mutex: Mutex,
  transform: (DoseAnswerInternalState.Loaded) -> DoseAnswerInternalState.Loaded,
) {
  scope.launch {
    mutex.withLock {
      updateLoaded(transform)
    }
  }
}

private fun MutableStateFlow<DoseAnswerInternalState>.updateLoaded(
  transform: (DoseAnswerInternalState.Loaded) -> DoseAnswerInternalState.Loaded,
) {
  update { current ->
    if (current is DoseAnswerInternalState.Loaded) transform(current) else current
  }
}

private fun DoseAnswerInternalState.toUiState(dueAt: LocalDateTime): DoseAnswerUiState {
  val content = when (this) {
    DoseAnswerInternalState.Loading -> DoseAnswerContentState.Loading
    DoseAnswerInternalState.LoadError -> DoseAnswerContentState.Error
    is DoseAnswerInternalState.Loaded -> toContentState()
  }
  return DoseAnswerUiState(dueAt = dueAt, content = content)
}

private fun DoseAnswerInternalState.Loaded.toContentState(): DoseAnswerContentState = when {
  statuses.isEmpty() -> DoseAnswerContentState.Empty
  statuses.all { it.intake != null } -> DoseAnswerContentState.AllAnswered
  else -> buildActiveContentState()
}

private fun DoseAnswerInternalState.Loaded.buildActiveContentState(): DoseAnswerContentState.Active {
  val nowLocal = now.toLocalDateTime(timeZone)
  val nowMinute = LocalDateTime(nowLocal.date, LocalTime(nowLocal.hour, nowLocal.minute))
  val items = statuses.map { status ->
    val dose = status.dose
    val answer = when (val intake = status.intake) {
      null -> DoseItemAnswer.Unanswered
      is Intake.Taken -> DoseItemAnswer.Taken(
        takenAt = intake.takenAt.toLocalDateTime(timeZone).time,
        amount = intake.amount,
      )
      is Intake.Skipped -> DoseItemAnswer.Skipped
    }
    DoseAnswerItem(
      doseRef = dose.ref,
      medicationId = dose.medication.id,
      medicationTitle = dose.medication.displayLabel(),
      form = dose.medication.form,
      unit = dose.medication.unit,
      scheduledAmount = dose.amount,
      effectiveAmount = effectiveTakeFor(status).amount,
      answer = answer,
      isExpanded = dose.ref in expandedDoses,
    )
  }
  val takenAt = when (val choice = selectedTakenTime) {
    TakenTimeChoice.DefaultNow -> nowLocal.time
    is TakenTimeChoice.Explicit -> choice.dateTime.time
  }
  val isTakenAtNow = when (val choice = selectedTakenTime) {
    TakenTimeChoice.DefaultNow -> true
    is TakenTimeChoice.Explicit -> choice.dateTime == nowMinute
  }
  return DoseAnswerContentState.Active(
    items = items,
    takenAt = takenAt,
    isTakenAtNow = isTakenAtNow,
    showTimePicker = showTimePicker,
    timePickerError = timePickerError,
    editingAmountFor = editingAmountFor,
    writeErrorId = writeErrorId,
  )
}
