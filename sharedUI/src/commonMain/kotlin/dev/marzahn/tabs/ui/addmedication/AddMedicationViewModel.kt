package dev.marzahn.tabs.ui.addmedication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.MedicationRepository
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
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

@ConsistentCopyVisibility
internal data class MedicationChoice private constructor(val name: String, val entry: CatalogueEntry?) {
  constructor(entry: CatalogueEntry) : this(entry.name, entry)
  constructor(query: String) : this(query.trim(), null)
}

class AddMedicationViewModel(
  private val medicationRepository: MedicationRepository,
  private val scheduleRepository: ScheduleRepository,
  private val doses: Doses,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val savedNoticeHolder: SavedMedicationNoticeHolder,
) : ViewModel() {

  private var nextFocusRequestId = 1
  private var hasSaved = false
  private var choice: MedicationChoice? = null
  private val _showDetails = MutableStateFlow(false)
  internal val showDetails = _showDetails.asStateFlow()

  internal fun choose(selection: MedicationChoice) {
    if (_showDetails.value) return
    if (selection != choice) {
      choice = selection
      _uiState.value = AddMedicationUiState(
        initialStartDate = clock.now().toLocalDateTime(timeZoneProvider.current()).date,
        name = selection.name,
        strength = selection.entry?.strength.orEmpty(),
        form = selection.entry?.form,
        unit = selection.entry?.form?.defaultUnit.orEmpty(),
      )
    }
    _showDetails.value = true
  }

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
      AddMedicationEvent.RequestClose -> requestClose()
      AddMedicationEvent.DismissDiscard -> dismissDiscard()
      AddMedicationEvent.ConfirmDiscard -> confirmDiscard()
      is MedicationFormEvent -> _uiState.update { if (it.isSaving) it else reduceMedicationFormEvent(it, event) }
      is MedicationLifecycleEvent -> Unit
    }
  }

  private fun requestClose() {
    val current = _uiState.value
    if (current.isSaving) return
    if (_showDetails.value) {
      _showDetails.value = false
    } else if (current.hasUnsavedChanges) {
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
      val schedule = validated.schedule
      if (schedule == null) {
        persistAsNeededMedication(validated.medication)
      } else {
        persistScheduledMedication(validated.medication, schedule)
      }
    }
  }

  private suspend fun persistAsNeededMedication(medication: Medication) {
    val saved = addAsNeededOrNull(medication)
    if (saved == null) {
      _uiState.update { it.copy(isSaving = false) }
      _effects.trySend(AddMedicationEffect.SaveFailed)
      return
    }
    hasSaved = true
    savedNoticeHolder.post(
      medicationName = saved.name,
      nextDoseAt = null,
      reminderScheduled = true,
      isAsNeeded = true,
    )
    _uiState.update { it.copy(isSaving = false) }
    _effects.trySend(AddMedicationEffect.Saved)
  }

  private suspend fun persistScheduledMedication(
    medication: Medication,
    schedule: ValidatedSchedule,
  ) {
    val saved = saveAtomicallyOrNull(medication, schedule)
    if (saved == null) {
      _uiState.update { it.copy(isSaving = false) }
      _effects.trySend(AddMedicationEffect.SaveFailed)
      return
    }
    hasSaved = true
    val nextDoseAt = findNextDoseAtSafely(doses, clock, timeZoneProvider, saved.medication.id)
    savedNoticeHolder.post(
      medicationName = saved.medication.name,
      nextDoseAt = nextDoseAt,
      reminderScheduled = saved.reminderScheduled,
      isAsNeeded = false,
    )
    _uiState.update { it.copy(isSaving = false) }
    _effects.trySend(AddMedicationEffect.Saved)
  }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun addAsNeededOrNull(medication: Medication): Medication? =
    try {
      medicationRepository.add(medication)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

  @Suppress("TooGenericExceptionCaught")
  private suspend fun saveAtomicallyOrNull(
    medication: Medication,
    schedule: ValidatedSchedule,
  ): SavedMedicationWithSchedule? =
    try {
      scheduleRepository.addMedicationWithSchedule(
        medication = medication,
        times = schedule.times,
        dayPattern = schedule.dayPattern,
        startDate = schedule.startDate,
        endDate = schedule.endDate,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

}
