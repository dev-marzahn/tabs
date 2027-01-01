package dev.marzahn.tabs.ui.addmedication

internal fun AddMedicationUiState.after(event: AddMedicationEvent): AddMedicationUiState = when (event) {
  is MedicationFormEvent -> reduceMedicationFormEvent(this, event)
  else -> error("Expected an event that changes the form, got $event")
}
