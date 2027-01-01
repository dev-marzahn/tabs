package dev.marzahn.tabs.ui.dose

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.database.ScreenWrites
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
    val takenAt: LocalDateTime,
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
) {
  val offersAnswers: Boolean
    get() = answer is DoseItemAnswer.Unanswered || isExpanded
}

sealed interface DoseAnswerDialog {
  data class TakenTime(val isLaterThanNow: Boolean = false) : DoseAnswerDialog

  data class EditAmount(val doseRef: DoseRef) : DoseAnswerDialog
}

sealed interface DoseAnswerContentState {
  val items: List<DoseAnswerItem>
    get() = emptyList()

  data object Loading : DoseAnswerContentState

  sealed interface Loaded : DoseAnswerContentState

  sealed interface Message : Loaded

  data class Active(
    override val items: List<DoseAnswerItem>,
    val takenAt: LocalTime,
    val isTakenAtNow: Boolean,
    val isSnoozeOffered: Boolean,
    val openDialog: DoseAnswerDialog? = null,
  ) : Loaded {
    val remainingCount: Int
      get() = items.count { it.answer is DoseItemAnswer.Unanswered }
  }

  data class AllAnswered(override val items: List<DoseAnswerItem>) : Message

  data object Empty : Message

  data object Error : Message
}

data class DoseAnswerUiState(
  val dueAt: LocalDateTime,
  val content: DoseAnswerContentState = DoseAnswerContentState.Loading,
  val snooze: SnoozeStep = SnoozeStep.Idle,
  val writeErrorId: Int? = null,
) {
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
    val openDialog: DoseAnswerDialog? = null,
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

@Suppress("LongParameterList")
class DoseAnswerViewModel(
  private val dueAt: LocalDateTime,
  doses: Doses,
  snooze: DoseAnswerSnooze,
  screenWrites: ScreenWrites,
  private val intakeRepository: IntakeRepository,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) : ViewModel() {

  private val session =
    DoseAnswerSession(dueAt, doses, snooze, timeZoneProvider, clock, screenWrites, viewModelScope)

  internal val answerSaves: AnswerSaves = session.saves

  val uiState: StateFlow<DoseAnswerUiState> =
    combine(session.state, snooze.step) { answers, step ->
      val writeErrorId = (answers as? DoseAnswerInternalState.Loaded)?.writeErrorId
      DoseAnswerUiState(dueAt, answers.toContentState(), step, writeErrorId)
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
    state.copy(openDialog = if (open) DoseAnswerDialog.TakenTime() else null)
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
      state.copy(openDialog = DoseAnswerDialog.TakenTime(isLaterThanNow = true))
    } else {
      state.copy(
        selectedTakenTime = TakenTimeChoice.Explicit(resolved.dateTime),
        openDialog = null,
        now = now,
        timeZone = timeZone,
      )
    }
  }

  fun onEditAmount(doseRef: DoseRef?) = session.onTap { state ->
    state.copy(openDialog = doseRef?.let(DoseAnswerDialog::EditAmount))
  }

  fun onConfirmAmount(
    doseRef: DoseRef,
    amount: Amount,
  ) = session.onTap { state ->
    state.copy(
      customAmounts = state.customAmounts + (doseRef to amount),
      openDialog = null,
    )
  }

  fun onDismissWriteError(id: Int) = session.updateLoaded { state ->
    if (state.writeErrorId == id) state.copy(writeErrorId = null) else state
  }

  fun onTake(doseRef: DoseRef) = session.onAnswerTap { state, now, timeZone ->
    val status = state.statusToAnswer(doseRef) ?: return@onAnswerTap null
    listOf(intakeRepository.record(state.takenIntakeFor(status, answeredAt = now, timeZone)))
  }

  fun onSkip(doseRef: DoseRef) = session.onAnswerTap { state, now, _ ->
    val status = state.statusToAnswer(doseRef) ?: return@onAnswerTap null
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

  fun onSnooze() = session.onSnoozeTap()
}

private fun DoseAnswerInternalState.Loaded.statusToAnswer(doseRef: DoseRef): DoseStatus? =
  statuses.firstOrNull { it.dose.ref == doseRef && (it.intake == null || doseRef in expandedDoses) }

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
    statuses.all { it.intake != null } -> DoseAnswerContentState.AllAnswered(statuses.map(::itemFor))
    else -> buildActiveContentState()
  }
}

private fun DoseAnswerInternalState.Loaded.itemFor(status: DoseStatus): DoseAnswerItem {
  val dose = status.dose
  return DoseAnswerItem(
    doseRef = dose.ref,
    medicationId = dose.medication.id,
    medicationTitle = dose.medication.displayLabel(),
    form = dose.medication.form,
    unit = dose.medication.unit,
    scheduledAmount = dose.amount,
    effectiveAmount = effectiveTakeFor(status).amount,
    answer = when (val intake = status.intake) {
      null -> DoseItemAnswer.Unanswered
      is Intake.Taken -> DoseItemAnswer.Taken(
        takenAt = intake.takenAt.toLocalDateTime(timeZone),
        amount = intake.amount,
      )
      is Intake.Skipped -> DoseItemAnswer.Skipped
    },
    isExpanded = dose.ref in expandedDoses,
  )
}

private fun DoseAnswerInternalState.Loaded.buildActiveContentState(): DoseAnswerContentState.Active {
  val nowLocal = now.toLocalDateTime(timeZone)
  val nowMinute = LocalDateTime(nowLocal.date, LocalTime(nowLocal.hour, nowLocal.minute))
  val takenAt = when (val choice = selectedTakenTime) {
    TakenTimeChoice.DefaultNow -> nowLocal.time
    is TakenTimeChoice.Explicit -> choice.dateTime.time
  }
  val isTakenAtNow = when (val choice = selectedTakenTime) {
    TakenTimeChoice.DefaultNow -> true
    is TakenTimeChoice.Explicit -> choice.dateTime == nowMinute
  }
  return DoseAnswerContentState.Active(
    items = statuses.map(::itemFor),
    takenAt = takenAt,
    isTakenAtNow = isTakenAtNow,
    isSnoozeOffered = isSnoozeOffered,
    openDialog = openDialog,
  )
}
