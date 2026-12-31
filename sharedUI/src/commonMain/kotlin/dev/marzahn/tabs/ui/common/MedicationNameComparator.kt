package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Medication

internal val MedicationNameComparator = compareBy<Medication>(
  { it.name.lowercase() },
  { it.name },
  { it.id },
)
