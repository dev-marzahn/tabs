package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal fun medicationsOnEveryChange(
  medicationRepository: MedicationRepository,
  scheduleRepository: ScheduleRepository,
  intakeRepository: IntakeRepository,
): Flow<List<Medication>> = combine(
  medicationRepository.observeAll(),
  scheduleRepository.observeChanges(),
  intakeRepository.observeChanges(),
) { medications, _, _ -> medications }
