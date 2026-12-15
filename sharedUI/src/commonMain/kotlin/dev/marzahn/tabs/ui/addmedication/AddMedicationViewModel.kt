package dev.marzahn.tabs.ui.addmedication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.SavedMedicationWithSchedule
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class AddMedicationViewModel(
  private val scheduleRepository: ScheduleRepository,
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val savedNoticeHolder: SavedMedicationNoticeHolder,
) : ViewModel() {

  private var nextEntryId = 1
  private var nextFocusRequestId = 1
  private var hasSaved = false

  private val _uiState = MutableStateFlow(
    AddMedicationUiState(
      initialStartDate = clock.now().toLocalDateTime(timeZoneProvider.current()).date,
    ),
  )
  val uiState: StateFlow<AddMedicationUiState> = _uiState.asStateFlow()

  private val _effects = Channel<AddMedicationEffect>(Channel.BUFFERED)
  val effects: Flow<AddMedicationEffect> = _effects.receiveAsFlow()

  fun onEvent(event: AddMedicationEvent) {
    when (event) {
      AddMedicationEvent.Save -> submitSave()
      AddMedicationEvent.AddTime -> addTimeEntry()
      AddMedicationEvent.RequestClose -> requestClose()
      AddMedicationEvent.DismissDiscard -> dismissDiscard()
      AddMedicationEvent.ConfirmDiscard -> confirmDiscard()
      else -> _uiState.update { reduceFormEvent(it, event) }
    }
  }

  private fun addTimeEntry() {
    val newId = nextEntryId++
    _uiState.update { state ->
      state.copy(times = state.times + TimeEntryUiState(id = newId))
    }
  }

  private fun requestClose() {
    val current = _uiState.value
    if (current.isSaving) return
    if (current.hasUnsavedChanges) {
      _uiState.update { it.copy(showDiscardDialog = true) }
    } else {
      _effects.trySend(AddMedicationEffect.Dismissed)
    }
  }

  private fun dismissDiscard() {
    if (_uiState.value.isSaving) return
    _uiState.update { it.copy(showDiscardDialog = false) }
  }

  private fun confirmDiscard() {
    if (_uiState.value.isSaving) return
    _uiState.update { it.copy(showDiscardDialog = false) }
    _effects.trySend(AddMedicationEffect.Dismissed)
  }

  private fun submitSave() {
    val current = _uiState.value
    if (current.isSaving || hasSaved) return

    val result = validateAddMedicationForm(current)
    val validated = result.validated
    if (validated == null) {
      val focusTarget = result.firstError?.let {
        FormFocusRequest(target = it, requestId = nextFocusRequestId++)
      }
      _uiState.value = result.updatedState.copy(focusRequest = focusTarget)
      return
    }

    _uiState.value = result.updatedState.copy(isSaving = true, focusRequest = null)
    viewModelScope.launch {
      persistMedicationAndSchedule(validated)
    }
  }

  private suspend fun persistMedicationAndSchedule(validated: ValidatedAddMedication) {
    val saved = saveAtomicallyOrNull(validated)
    if (saved == null) {
      _uiState.update { it.copy(isSaving = false) }
      _effects.trySend(AddMedicationEffect.SaveFailed)
      return
    }
    hasSaved = true
    val nextDoseAt = findNextDoseAtSafely(saved.medication.id)
    savedNoticeHolder.post(
      medicationName = saved.medication.name,
      nextDoseAt = nextDoseAt,
      reminderScheduled = saved.reminderScheduled,
    )
    _uiState.update { it.copy(isSaving = false) }
    _effects.trySend(AddMedicationEffect.Saved)
  }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun saveAtomicallyOrNull(
    validated: ValidatedAddMedication,
  ): SavedMedicationWithSchedule? =
    try {
      scheduleRepository.addMedicationWithSchedule(
        medication = validated.medication,
        times = validated.times,
        dayPattern = validated.dayPattern,
        startDate = validated.startDate,
        endDate = validated.endDate,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun findNextDoseAtSafely(medicationId: Long): LocalDateTime? =
    try {
      val now = clock.now()
      val timeZone = timeZoneProvider.current()
      doses.nextDoseFor(medicationId, now, timeZone)?.fireAt?.toLocalDateTime(timeZone)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
}

private fun reduceFormEvent(
  state: AddMedicationUiState,
  event: AddMedicationEvent,
): AddMedicationUiState =
  reduceMedicationFieldEvent(state, event)
    ?: reduceScheduleEvent(state, event)
    ?: reduceDateEvent(state, event)

private fun reduceMedicationFieldEvent(
  state: AddMedicationUiState,
  event: AddMedicationEvent,
): AddMedicationUiState? = when (event) {
  is AddMedicationEvent.NameChanged -> state.copy(name = event.value, nameError = false)
  is AddMedicationEvent.StrengthChanged -> state.copy(strength = event.value)
  is AddMedicationEvent.FormSelected -> applyFormSelection(state, event.form)
  is AddMedicationEvent.UnitChanged -> state.copy(unit = event.value, unitError = false)
  else -> null
}

private fun reduceScheduleEvent(
  state: AddMedicationUiState,
  event: AddMedicationEvent,
): AddMedicationUiState? = when (event) {
  is AddMedicationEvent.TimeSelected -> updateTimeEntry(state, event.entryId) {
    it.copy(time = event.time, timeError = null)
  }
  is AddMedicationEvent.AmountChanged -> updateTimeEntry(state, event.entryId) {
    it.copy(amountText = event.value, amountError = false)
  }
  is AddMedicationEvent.FractionToggled -> updateTimeEntry(state, event.entryId) {
    val nextFraction = if (it.fraction == event.fraction) null else event.fraction
    it.copy(fraction = nextFraction, amountError = false)
  }
  is AddMedicationEvent.RemoveTime -> {
    if (state.times.size <= 1) state else state.copy(times = state.times.filterNot { it.id == event.entryId })
  }
  is AddMedicationEvent.DayPatternSelected -> state.copy(
    dayPatternMode = event.mode,
    weekdaysError = false,
    intervalDaysError = false,
  )
  is AddMedicationEvent.WeekdayToggled -> {
    val updated = if (event.day in state.selectedWeekdays) {
      state.selectedWeekdays - event.day
    } else {
      state.selectedWeekdays + event.day
    }
    state.copy(selectedWeekdays = updated, weekdaysError = false)
  }
  is AddMedicationEvent.IntervalDaysChanged -> state.copy(
    intervalDaysText = filterIntervalDaysInput(event.value),
    intervalDaysError = false,
  )
  else -> null
}

private fun reduceDateEvent(
  state: AddMedicationUiState,
  event: AddMedicationEvent,
): AddMedicationUiState = when (event) {
  is AddMedicationEvent.StartDateSelected -> state.copy(startDate = event.date, endDateError = false)
  is AddMedicationEvent.EndDateSelected -> state.copy(endDate = event.date, endDateError = false)
  AddMedicationEvent.ClearEndDate -> state.copy(endDate = null, endDateError = false)
  AddMedicationEvent.FocusHandled -> state.copy(focusRequest = null)
  else -> state
}

private fun applyFormSelection(
  state: AddMedicationUiState,
  form: MedicationForm,
): AddMedicationUiState {
  val updatedTimes = if (form.usesVulgarFractions) {
    state.times
  } else {
    state.times.map { it.copy(fraction = null) }
  }
  return state.copy(
    form = form,
    unit = form.defaultUnit.orEmpty(),
    formError = false,
    unitError = false,
    times = updatedTimes,
  )
}

private fun updateTimeEntry(
  state: AddMedicationUiState,
  entryId: Int,
  transform: (TimeEntryUiState) -> TimeEntryUiState,
): AddMedicationUiState = state.copy(
  times = state.times.map { if (it.id == entryId) transform(it) else it },
)
