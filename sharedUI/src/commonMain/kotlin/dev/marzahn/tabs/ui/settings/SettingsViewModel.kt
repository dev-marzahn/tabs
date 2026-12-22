package dev.marzahn.tabs.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.repository.MedicationRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SettingsUiState {
  data object Loading : SettingsUiState

  data class Error(val cause: Throwable) : SettingsUiState

  data class Content(val hasMedications: Boolean) : SettingsUiState
}

class SettingsViewModel(medicationRepository: MedicationRepository) : ViewModel() {
  val uiState: StateFlow<SettingsUiState> = medicationRepository.observeAll()
    .map<_, SettingsUiState> { SettingsUiState.Content(hasMedications = it.isNotEmpty()) }
    .catch { emit(SettingsUiState.Error(it)) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState.Loading)
}
