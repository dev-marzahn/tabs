package dev.marzahn.tabs.ui.addmedication

internal fun testFormContext(onEvent: (AddMedicationEvent) -> Unit = {}) = MedicationFormContext(
  is24Hour = true,
  focusRegistry = AddMedicationFocusRegistry(),
  onOpenPicker = {},
  onEvent = onEvent,
)
