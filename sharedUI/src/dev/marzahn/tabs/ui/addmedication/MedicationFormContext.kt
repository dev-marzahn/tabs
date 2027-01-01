package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.Immutable

@Immutable
internal class MedicationFormContext(
  val is24Hour: Boolean,
  val focusRegistry: AddMedicationFocusRegistry,
  val onOpenPicker: (ActivePicker) -> Unit,
  val onEvent: (AddMedicationEvent) -> Unit,
)
