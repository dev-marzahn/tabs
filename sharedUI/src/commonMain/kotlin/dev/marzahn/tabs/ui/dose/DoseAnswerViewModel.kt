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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
    val isSnoozeOffered: Boolean,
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
  val snooze: SnoozeStep = SnoozeStep.Idle,
  val answerSaves: AnswerSaves = AnswerSaves.None,
) {
  val writeErrorId: Int?
    get() = (content as? DoseAnswerContentState.Active)?.writeErrorId
  val goesToToday: Boolean
    get() = snooze == SnoozeStep.SaidOnToday && writeErrorId == null
}

internal sealed interface TakenTimeChoice {
  data object DefaultNow : TakenTimeChoice

  data class Explicit(val dateTime: LocalDateTime) : TakenTimeChoice
}

internal sealed interface DoseAnswerInternalState {
  data object Loading : DoseAnswerInternalState

  data object LoadError : DoseAnswerInternalState

  data class Loaded(
    val statuses: List<DoseStatus>,
    val now: Instant,
    val timeZone: TimeZone,
    val isSnoozeOffered: Boolean,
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

private data class EffectiveTake(
  val amount: Amount,
  val takenAt: Instant,
)

class DoseAnswerViewModel(
  private val dueAt: LocalDateTime,
  doses: Doses,
  snooze: DoseAnswerSnooze,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {

  private val session = DoseAnswerSession(dueAt, doses, snooze, timeZoneProvider, clock, viewModelScope)

  val uiState: StateFlow<DoseAnswerUiState> =
    combine(session.state, snooze.step, session.saves) { answers, step, saves ->
      DoseAnswerUiState(dueAt, answers.toContentState(), step, saves)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DoseAnswerUiState(dueAt = dueAt),
    )

  init {
    onResume()
  }

  fun onResume() = session.refresh()

  fun onToggleExpanded(doseRef: DoseRef) = session.onTap { state ->
    val updated = if (doseRef in state.expandedDoses) {
      state.expandedDoses - doseRef
    } else {
      state.expandedDoses + doseRef
    }
    state.copy(expandedDoses = updated)
  }

  fun onTimePickerChange(open: Boolean) = session.onTap { state ->
    state.copy(showTimePicker = open, timePickerError = false)
  }

  fun onConfirmTakenTime(
    hour: Int,
    minute: Int,
  ) = session.onTap { state ->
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

  fun onEditAmount(doseRef: DoseRef?) = session.onTap { state -> state.copy(editingAmountFor = doseRef) }

  fun onConfirmAmount(
    doseRef: DoseRef,
    amount: Amount,
  ) = session.onTap { state ->
    state.copy(
      customAmounts = state.customAmounts + (doseRef to amount),
      editingAmountFor = null,
    )
  }

  fun onDismissWriteError(id: Int) = session.updateLoaded { state ->
    if (state.writeErrorId == id) state.copy(writeErrorId = null) else state
  }

  fun onTake(doseRef: DoseRef) = session.onAnswerTap { state, now, timeZone ->
    val status = state.statusOf(doseRef) ?: return@onAnswerTap null
    listOf(intakeRepository.record(state.takenIntakeFor(status, answeredAt = now, timeZone)))
  }

  fun onSkip(doseRef: DoseRef) = session.onAnswerTap { state, now, _ ->
    val status = state.statusOf(doseRef) ?: return@onAnswerTap null
    val intake = Intake.Skipped(
      medicationId = status.dose.medication.id,
      dose = doseRef,
      skippedAt = now,
    )
    intakeRepository.record(intake)
    listOf(intake)
  }

  fun onTakeAll() = session.onAnswerTap { state, now, timeZone ->
    val unanswered = state.statuses.filter { it.intake == null }
    if (unanswered.isEmpty()) return@onAnswerTap null
    intakeRepository.recordAll(unanswered.map { state.takenIntakeFor(it, answeredAt = now, timeZone) })
  }

  fun onAcknowledgeAllSaved() = session.acknowledgeAllSaved()

  fun onSnooze() = session.onSnoozeTap()
}

private fun DoseAnswerInternalState.Loaded.statusOf(doseRef: DoseRef): DoseStatus? =
  statuses.firstOrNull { it.dose.ref == doseRef }

private fun DoseAnswerInternalState.Loaded.takenIntakeFor(
  status: DoseStatus,
  answeredAt: Instant,
  timeZone: TimeZone,
): Intake.Taken {
  val effective = effectiveTakeFor(status, atNow = answeredAt, atTimeZone = timeZone)
  return Intake.Taken(
    medicationId = status.dose.medication.id,
    dose = status.dose.ref,
    takenAt = effective.takenAt,
    amount = effective.amount,
    recordedAt = answeredAt,
  )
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

private fun DoseAnswerInternalState.toContentState(): DoseAnswerContentState = when (this) {
  DoseAnswerInternalState.Loading -> DoseAnswerContentState.Loading
  DoseAnswerInternalState.LoadError -> DoseAnswerContentState.Error
  is DoseAnswerInternalState.Loaded -> when {
    statuses.isEmpty() -> DoseAnswerContentState.Empty
    statuses.all { it.intake != null } -> DoseAnswerContentState.AllAnswered
    else -> buildActiveContentState()
  }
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
    isSnoozeOffered = isSnoozeOffered,
    showTimePicker = showTimePicker,
    timePickerError = timePickerError,
    editingAmountFor = editingAmountFor,
    writeErrorId = writeErrorId,
  )
}
