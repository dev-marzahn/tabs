package dev.marzahn.tabs.ui.intake

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.minuteTickerFlow
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private data class EditedIntake(
  val id: Long,
  val summary: SavedIntakeSummary,
  val takenAt: Instant,
  val day: LocalDate,
  val zone: TimeZone,
)

private data class IntakeFormModel(
  val choices: List<Medication>,
  val draft: IntakeDraft,
  val initialDraft: IntakeDraft = draft,
  val editing: EditedIntake? = null,
  val errors: IntakeFormErrors = IntakeFormErrors(),
  val isSaving: Boolean = false,
  val dialog: IntakeDialog? = null,
) {
  val hasUnsavedChanges: Boolean
    get() = draft != initialDraft

  fun refresh(active: List<Medication>): IntakeFormModel {
    val selected = draft.medication ?: return copy(choices = active)
    val updated = active.firstOrNull { it.id == selected.id }
    return if (updated == null) copy(
      choices = active,
      draft = draft.copy(medication = null),
      errors = errors.copy(medicationMissing = false, medicationGone = true),
    ) else copy(
      choices = active,
      draft = draft.select(updated),
      initialDraft = if (initialDraft.medication?.id == updated.id) initialDraft.select(updated) else initialDraft,
    )
  }
}

class IntakeFormViewModel(
  target: IntakeTarget,
  medicationRepository: MedicationRepository,
  unscheduledIntakeRepository: UnscheduledIntakeRepository,
  noticeHolder: IntakeNoticeHolder,
  clock: Clock,
  timeZoneProvider: TimeZoneProvider,
) : ViewModel() {
  private val session = IntakeFormSession(
    scope = viewModelScope,
    target = target,
    store = IntakeFormSession.Store(medicationRepository, unscheduledIntakeRepository),
    noticeHolder = noticeHolder,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
  )
  val isEditRoute = target is IntakeTarget.Edit
  val uiState = session.uiState
  val effects = session.effects

  fun onMedicationSelected(medication: Medication) = session.updateModel {
    if (isEditRoute || medication !in it.choices) it else it.copy(
      draft = it.draft.select(medication),
      errors = it.errors.copy(medicationMissing = false, medicationGone = false),
    )
  }

  fun onAmountChange(text: String) = session.updateModel {
    it.copy(draft = it.draft.copy(amountText = text), errors = it.errors.copy(amount = false))
  }

  fun onFractionToggle(fraction: AmountFraction) = session.updateModel {
    val next = if (it.draft.fraction == fraction) null else fraction
    it.copy(draft = it.draft.copy(fraction = next), errors = it.errors.copy(amount = false))
  }

  fun onTimeSelected(time: LocalTime) = session.updateModel { it.copy(draft = it.draft.copy(selectedTime = time)) }

  fun onRequestClose() {
    if (session.model?.hasUnsavedChanges == true) {
      session.updateModel { it.copy(dialog = IntakeDialog.Discard) }
    } else if (session.model?.isSaving != true) {
      session.finish()
    }
  }

  fun onRequestRemove() = session.updateModel {
    if (it.editing == null) it else it.copy(dialog = IntakeDialog.Remove)
  }

  fun onDismissDialog() = session.updateModel { it.copy(dialog = null) }

  fun onConfirmDiscard() = session.finish()

  fun onConfirmRemove() = session.remove()

  fun onSave() = session.save()
}

private class IntakeFormSession(
  private val scope: CoroutineScope,
  private val target: IntakeTarget,
  private val store: Store,
  private val noticeHolder: IntakeNoticeHolder,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  var model: IntakeFormModel? = null
    private set
  private var hasFinished = false
  private val _uiState = MutableStateFlow<IntakeUiState>(IntakeUiState.Loading)
  val uiState: StateFlow<IntakeUiState> = _uiState.asStateFlow()
  private val _effects = Channel<IntakeEffect>(Channel.BUFFERED)
  val effects: Flow<IntakeEffect> = _effects.receiveAsFlow()

  init {
    scope.launch {
      minuteTickerFlow(clock).collect { model?.let { current -> publish(current) } }
    }
    scope.launch {
      when (target) {
        is IntakeTarget.Log -> observeChoices(target.medicationId)
        is IntakeTarget.Edit -> loadIntake(target.intakeId)
      }
    }
  }

  fun remove() {
    val current = model?.takeUnless { it.isSaving || hasFinished } ?: return
    val editing = current.editing?.takeUnless {
      expired(current, clock.now().toLocalDateTime(timeZoneProvider.current()).date)
    } ?: return
    publish(current.copy(dialog = null, isSaving = true))
    scope.launch {
      store.delete(editing.id)
        .onSuccess { finish(IntakeOutcome.Removed) }
        .onFailure { saveFailed() }
    }
  }

  fun save() {
    val current = model?.takeUnless { it.isSaving || hasFinished } ?: return
    val zone = timeZoneProvider.current()
    val now = clock.now()
    val local = now.toLocalDateTime(zone)
    if (expired(current, local.date)) return
    val draft = current.draft
    val medication = draft.medication
    val amount = current.editing?.summary?.amount?.takeIf {
      draft.amountText == current.initialDraft.amountText && draft.fraction == current.initialDraft.fraction
    } ?: draft.parsedAmount()
    val time = resolveTimeField(draft.selectedTime, local, zone)
    val errors = current.errors.copy(
      medicationMissing = medication == null && !current.errors.medicationGone,
      amount = amount == null,
    )
    if (medication == null || amount == null || time.isError) {
      publish(current.copy(errors = errors), zone, local)?.focusOnFirstWrongField()?.let(_effects::trySend)
    } else {
      val takenAt = when {
        draft.selectedTime == null -> now
        current.editing != null && draft.selectedTime == current.editing.summary.takenAt -> current.editing.takenAt
        else -> LocalDateTime(local.date, draft.selectedTime).toInstant(zone)
      }
      publish(current.copy(isSaving = true, errors = errors), zone, local)
      val entry = UnscheduledIntakeEntry(amount, takenAt, recordedAt = now, zone)
      scope.launch { persist(current.editing, medication, entry) }
    }
  }

  private suspend fun persist(editing: EditedIntake?, medication: Medication, entry: UnscheduledIntakeEntry) {
    val saved = store.save(editing, medication, entry).getOrNull()
    when {
      saved != null && editing == null -> finish(
        IntakeOutcome.Logged(medication.name, saved.takenAt.toLocalDateTime(entry.timeZone).time),
      )
      saved != null -> finish(IntakeOutcome.Saved)
      editing != null && store.isIntakeGone(editing) -> finish(IntakeOutcome.Gone)
      editing == null && store.isMedicationGone(medication.id) -> model?.let { current ->
        publish(current.refresh(current.choices.filterNot { it.id == medication.id }).copy(isSaving = false))
          ?.focusOnFirstWrongField()
          ?.let(_effects::trySend)
      }
      else -> saveFailed()
    }
  }

  private suspend fun observeChoices(preselectedId: Long?) {
    store.activeMedications.catch { failLoad() }.collect { active ->
      val choices = active.sortedWith(compareBy<Medication> { it.name.lowercase() }.thenBy { it.id })
      val preselected = choices.firstOrNull { it.id == preselectedId }
      publish(
        model?.refresh(choices) ?: IntakeFormModel(
          choices = choices,
          draft = IntakeDraft(preselected),
          errors = IntakeFormErrors(medicationGone = preselectedId != null && preselected == null),
        ),
      )
    }
  }

  private suspend fun loadIntake(intakeId: Long) {
    val zone = timeZoneProvider.current()
    val day = clock.now().toLocalDateTime(zone).date
    val loaded = store.load(intakeId, day, zone).getOrElse { return failLoad() }
    if (loaded == null) finish(IntakeOutcome.Gone) else publish(loaded)
  }

  class Store(
    private val medicationRepository: MedicationRepository,
    private val unscheduledIntakeRepository: UnscheduledIntakeRepository,
  ) {
    val activeMedications get() = medicationRepository.observeActive()

    suspend fun delete(id: Long) = runCatchingNonCancellation { unscheduledIntakeRepository.delete(id) }

    suspend fun save(
      editing: EditedIntake?,
      medication: Medication,
      entry: UnscheduledIntakeEntry,
    ) = runCatchingNonCancellation {
      if (editing == null) {
        unscheduledIntakeRepository.record(medication.id, entry, medication)
      } else {
        unscheduledIntakeRepository.update(editing.id, entry)
      }
    }

    suspend fun load(intakeId: Long, day: LocalDate, zone: TimeZone) = runCatchingNonCancellation {
      val intake = unscheduledIntakeRepository.forDate(day, zone).firstOrNull { it.id == intakeId }
        ?: return@runCatchingNonCancellation null
      val medication = requireNotNull(medicationRepository.getById(intake.medicationId))
      val time = intake.takenAt.toLocalDateTime(zone).time
      val minute = LocalTime(time.hour, time.minute)
      val summary = SavedIntakeSummary(medication, intake.amount, minute)
      IntakeFormModel(
        choices = listOf(medication),
        draft = draftFromAmount(medication, intake.amount, minute),
        editing = EditedIntake(intake.id, summary, intake.takenAt, day, zone),
      )
    }

    suspend fun isIntakeGone(editing: EditedIntake): Boolean = runCatchingNonCancellation {
      unscheduledIntakeRepository.forDate(editing.day, editing.zone).none { it.id == editing.id }
    }.getOrDefault(false)

    suspend fun isMedicationGone(medicationId: Long): Boolean = runCatchingNonCancellation {
      medicationRepository.getById(medicationId)?.isArchived != false
    }.getOrDefault(false)
  }

  private fun saveFailed() {
    model?.let { publish(it.copy(isSaving = false)) }
    if (!hasFinished) _effects.trySend(IntakeEffect.SaveFailed)
  }

  private fun failLoad() {
    model = null
    _uiState.value = IntakeUiState.Error(isEdit = target is IntakeTarget.Edit)
  }

  fun finish(outcome: IntakeOutcome? = null) {
    if (hasFinished) return
    hasFinished = true
    outcome?.let(noticeHolder::post)
    _effects.trySend(IntakeEffect.Close)
  }

  private fun expired(current: IntakeFormModel, today: LocalDate): Boolean {
    val expired = current.editing != null && current.editing.day != today
    if (expired) finish(if (current.hasUnsavedChanges) IntakeOutcome.Expired else null)
    return expired
  }

  fun updateModel(transform: (IntakeFormModel) -> IntakeFormModel) {
    val current = model?.takeUnless { it.isSaving } ?: return
    publish(transform(current))
  }

  private fun publish(
    next: IntakeFormModel,
    zone: TimeZone = timeZoneProvider.current(),
    local: LocalDateTime = clock.now().toLocalDateTime(zone),
  ): IntakeUiState.Form? {
    if (hasFinished || (!next.isSaving && expired(next, local.date))) return null
    model = next
    val form = IntakeUiState.Form(
      saved = next.editing?.summary,
      choices = next.choices,
      showChoicesHelp = target == IntakeTarget.Log(medicationId = null),
      draft = next.draft,
      time = resolveTimeField(next.draft.selectedTime, local, zone),
      errors = next.errors,
      isSaving = next.isSaving,
      interceptsSystemBack = next.isSaving || next.hasUnsavedChanges,
      dialog = next.dialog,
    )
    _uiState.value = form
    return form
  }
}

private fun IntakeUiState.Form.focusOnFirstWrongField(): IntakeEffect? = firstWrongField?.let(IntakeEffect::FocusError)

private fun IntakeDraft.select(next: Medication): IntakeDraft {
  val unitChanged = medication != null && medication.unit != next.unit
  val incompatibleFraction = fraction != null && !next.form.usesVulgarFractions
  return if (unitChanged || incompatibleFraction) {
    IntakeDraft(next, selectedTime = selectedTime)
  } else {
    copy(medication = next)
  }
}
