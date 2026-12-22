package dev.marzahn.tabs.ui.addmedication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.SaveMedicationEditResult
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeKind.ChangedReminders
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

@Suppress("LongParameterList")
class EditMedicationViewModel(
  private val medicationId: Long,
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val medicationEditor: MedicationEditor,
  private val stockRepository: StockRepository,
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val editNoticeHolder: EditMedicationNoticeHolder,
) : ViewModel() {

  private var nextFocusRequestId = 1
  private var hasFinished = false

  private val _uiState = MutableStateFlow<EditMedicationUiState>(EditMedicationUiState.Loading)
  val uiState: StateFlow<EditMedicationUiState> = _uiState.asStateFlow()

  private val _effects = Channel<EditMedicationEffect>(Channel.BUFFERED)
  val effects: Flow<EditMedicationEffect> = _effects.receiveAsFlow()

  fun onEvent(event: AddMedicationEvent) {
    when (event) {
      AddMedicationEvent.RequestClose -> requestClose()
      AddMedicationEvent.DismissDiscard -> _uiState.updateReady { it.withoutDiscardPrompt() }
      AddMedicationEvent.ConfirmDiscard -> requestClose(discard = true)
      AddMedicationEvent.Save -> submitSave()
      AddMedicationEvent.RequestArchive -> setPendingAction(EditMedicationPendingAction.Archive)
      AddMedicationEvent.ConfirmArchive -> confirmAction(EditMedicationPendingAction.Archive)
      AddMedicationEvent.RequestDelete -> setPendingAction(EditMedicationPendingAction.Delete)
      AddMedicationEvent.ConfirmDelete -> confirmAction(EditMedicationPendingAction.Delete)
      AddMedicationEvent.DismissActionDialog -> setPendingAction(null)
      AddMedicationEvent.OpenStock -> readyForm?.effectOpeningStock()?.let { _effects.trySend(it) }
      is MedicationFormEvent -> _uiState.updateReady { if (it.isSaving) it else reduceMedicationFormEvent(it, event) }
    }
  }

  fun onResume() {
    val ready = _uiState.value as? EditMedicationUiState.Ready ?: return
    if (!ready.form.isSaving && !hasFinished) viewModelScope.launch { refreshIntakes() }
  }

  private suspend fun refreshIntakes() {
    runCatchingNonCancellation { medicationRepository.hasIntakes(medicationId) }.onSuccess { hasIntakes ->
      _uiState.updateReady { form ->
        val edit = form.mode as MedicationFormMode.Edit
        when {
          edit.hasIntakes == hasIntakes -> form
          hasIntakes -> form.lockForIntakes()
          else -> form.copy(mode = edit.copy(hasIntakes = false))
        }
      }
    }
  }

  init {
    viewModelScope.launch {
      runCatchingNonCancellation {
        val form = readEditForm(medicationId, medicationRepository, scheduleRepository, today)
        if (form == null) {
          finishWith(EditMedicationNoticeKind.Gone)
          return@launch
        }
        stockRepository.observe(medicationId).collect { stock ->
          _uiState.update { current ->
            val shown = (current as? EditMedicationUiState.Ready)?.form ?: form
            EditMedicationUiState.Ready(shown.withStockLevel(stock?.level))
          }
        }
      }.onFailure {
        _uiState.update { current -> current as? EditMedicationUiState.Ready ?: EditMedicationUiState.Error }
      }
    }
  }

  private fun requestClose(discard: Boolean = false) {
    val form = readyForm
    if (form?.isSaving == true) return
    val prompt = !discard && form?.hasUnsavedChanges == true
    _uiState.updateReady { it.copy(showDiscardDialog = prompt) }
    if (!prompt) _effects.trySend(EditMedicationEffect.Dismissed)
  }

  private fun setPendingAction(action: EditMedicationPendingAction?) {
    _uiState.updateReady { form ->
      val editMode = form.mode as? MedicationFormMode.Edit
      val blocked = editMode == null ||
        form.isSaving ||
        (action == EditMedicationPendingAction.Delete && editMode.hasIntakes)
      if (blocked) form else form.copy(mode = editMode.copy(pendingAction = action))
    }
  }

  private fun submitSave() {
    val ready = readyForm
    if (ready == null || ready.isSaving || hasFinished) return

    val current = ready.copy(today = today)
    val submission = prepareFormSaveSubmission(current) { nextFocusRequestId++ }
    _uiState.value = EditMedicationUiState.Ready(submission.nextState)
    val validated = submission.validated ?: return
    viewModelScope.launch { persistEdit(validated) }
  }

  private suspend fun persistEdit(validated: ValidatedAddMedication) {
    val saveResult = runCatchingNonCancellation {
      medicationEditor.saveEdit(medicationId, validated.details(), validated.schedule)
    }.getOrElse {
      reportFailure()
      return
    }
    when (saveResult) {
      SaveMedicationEditResult.Gone -> finishWith(EditMedicationNoticeKind.Gone)
      is SaveMedicationEditResult.Saved -> {
        val nextDoseAt = if (saveResult.medication.isAsNeeded) null else {
          findNextDoseAtSafely(doses, clock, timeZoneProvider, medicationId)
        }
        finishWith(
          ChangedReminders(EditAction.Saved, saveResult.medication.name, saveResult.reminderScheduled, nextDoseAt),
        )
      }
    }
  }

  private fun confirmAction(action: EditMedicationPendingAction) {
    val form = readyForm
    val editMode = form?.mode as? MedicationFormMode.Edit
    val canRun = form != null &&
      editMode != null &&
      !form.isSaving &&
      !hasFinished &&
      !(action == EditMedicationPendingAction.Delete && editMode.hasIntakes)
    if (!canRun) return

    _uiState.updateReady { it.copy(isSaving = true, mode = editMode.copy(pendingAction = null)) }
    viewModelScope.launch { performLifecycleAction(action, editMode.savedMedication.name) }
  }

  private suspend fun performLifecycleAction(
    action: EditMedicationPendingAction,
    savedName: String,
  ) {
    val notice = runCatchingNonCancellation {
      val current = medicationRepository.getById(medicationId)
      when {
        current == null || current.isArchived -> EditMedicationNoticeKind.Gone
        action == EditMedicationPendingAction.Delete && medicationRepository.hasIntakes(medicationId) -> {
          _uiState.updateReady { it.lockForIntakes().copy(isSaving = false) }
          return
        }
        action == EditMedicationPendingAction.Archive ->
          ChangedReminders(EditAction.Archived, savedName, medicationRepository.archive(medicationId).remindersUpdated)
        else ->
          ChangedReminders(EditAction.Deleted, savedName, medicationRepository.delete(medicationId).remindersUpdated)
      }
    }.getOrElse {
      reportFailure()
      return
    }
    finishWith(notice)
  }

  private suspend fun reportFailure() {
    refreshIntakes()
    _uiState.updateReady { it.copy(isSaving = false) }
    _effects.trySend(EditMedicationEffect.SaveFailed)
  }

  private fun finishWith(notice: EditMedicationNoticeKind) {
    hasFinished = true
    editNoticeHolder.post(notice)
    _uiState.updateReady { it.copy(isSaving = false) }
    _effects.trySend(EditMedicationEffect.Finished)
  }

  private val readyForm get() = (_uiState.value as? EditMedicationUiState.Ready)?.form

  private val today get() = clock.now().toLocalDateTime(timeZoneProvider.current()).date
}

private fun MutableStateFlow<EditMedicationUiState>.updateReady(
  transform: (AddMedicationUiState) -> AddMedicationUiState,
) {
  update { current ->
    if (current is EditMedicationUiState.Ready) EditMedicationUiState.Ready(transform(current.form)) else current
  }
}

private suspend fun readEditForm(
  medicationId: Long,
  medicationRepository: MedicationRepository,
  scheduleRepository: ScheduleRepository,
  today: LocalDate,
): AddMedicationUiState? {
  val medication = medicationRepository.getById(medicationId)?.takeUnless { it.isArchived } ?: return null
  val schedule = if (medication.isAsNeeded) null else {
    checkNotNull(scheduleRepository.getActiveForMedication(medicationId)) {
      "Active medication $medicationId has no active schedule"
    }
  }
  return buildEditFormState(medication, schedule, medicationRepository.hasIntakes(medicationId), today)
}

private fun AddMedicationUiState.withoutDiscardPrompt(): AddMedicationUiState =
  if (isSaving) this else copy(showDiscardDialog = false)

private fun AddMedicationUiState.withStockLevel(level: StockLevel?): AddMedicationUiState =
  copy(mode = (mode as MedicationFormMode.Edit).copy(stockLevel = level))

private fun AddMedicationUiState.effectOpeningStock(): EditMedicationEffect? = when {
  isSaving || isUnitChanged -> null
  (mode as MedicationFormMode.Edit).stockLevel == null -> EditMedicationEffect.SetStock
  else -> EditMedicationEffect.ShowStock
}

private fun AddMedicationUiState.lockForIntakes(): AddMedicationUiState {
  val edit = mode as MedicationFormMode.Edit
  val locked = copy(mode = edit.copy(hasIntakes = true, pendingAction = null))
  if (unit == edit.savedMedication.unit) return locked
  return locked.copy(
    unit = edit.savedMedication.unit,
    times = edit.savedSchedule?.let { initialTimeEntriesFor(it, edit.savedMedication.form) } ?: times,
    mode = edit.copy(hasIntakes = true, pendingAction = null, unitChangedClearedAmounts = false),
  )
}

private fun ValidatedAddMedication.details() = MedicationDetailsUpdate(
  name = medication.name,
  strength = medication.strength,
  form = medication.form,
  unit = medication.unit,
)

internal suspend fun findNextDoseAtSafely(
  doses: Doses,
  clock: Clock,
  timeZoneProvider: TimeZoneProvider,
  medicationId: Long,
): LocalDateTime? = runCatchingNonCancellation {
  val timeZone = timeZoneProvider.current()
  doses.nextDoseFor(medicationId, clock.now(), timeZone)?.fireAt?.toLocalDateTime(timeZone)
}.getOrNull()
