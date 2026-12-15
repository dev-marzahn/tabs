package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.toColumns
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class IntakeRepository(
  private val intakeDao: IntakeDao,
  private val reminderScheduler: ReminderScheduler,
) {
  suspend fun record(intake: Intake): Intake {
    val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
    val id = intakeDao.upsertForDose(intake.toEntity(), dose.toColumns())
    reminderScheduler.reschedule()
    return intake.withId(id)
  }

  suspend fun recordAll(intakes: List<Intake>): List<Intake> {
    if (intakes.isEmpty()) return emptyList()
    val entries = intakes.map { intake ->
      val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
      intake.toEntity() to dose.toColumns()
    }
    require(entries.mapTo(mutableSetOf()) { it.second }.size == entries.size) {
      "Duplicate DoseRef in batch"
    }
    val ids = intakeDao.upsertAllForDose(entries)
    reminderScheduler.reschedule()
    return intakes.zip(ids) { intake, id -> intake.withId(id) }
  }

  suspend fun clearForDose(dose: DoseRef) {
    intakeDao.deleteForDose(dose.scheduleId, dose.scheduledAt.toString())
    reminderScheduler.reschedule()
  }

  suspend fun deleteById(id: Long) {
    intakeDao.getById(id) ?: return
    intakeDao.deleteById(id)
    reminderScheduler.reschedule()
  }

  suspend fun getForDose(dose: DoseRef): Intake? =
    intakeDao.getForDose(dose.scheduleId, dose.scheduledAt.toString())?.toDomain()

  suspend fun getForScheduledRange(
    fromInclusive: LocalDate,
    toExclusive: LocalDate? = null,
  ): List<Intake> =
    intakeDao
      .getForScheduledRange(fromInclusive.toString(), toExclusive?.toString())
      .map { it.toDomain() }

  suspend fun getForMedication(medicationId: Long): List<Intake> =
    intakeDao.getForMedication(medicationId).map { it.toDomain() }

  suspend fun getAll(): List<Intake> = intakeDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Intake>> =
    intakeDao.observeAll().map { list -> list.map { it.toDomain() } }

  private fun Intake.withId(id: Long): Intake =
    when (this) {
      is Intake.Taken -> copy(id = id)
      is Intake.Skipped -> copy(id = id)
    }
}
