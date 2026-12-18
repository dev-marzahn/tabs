package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalTime
import kotlin.time.Clock

data class MedicationDetailsUpdate(
  val name: String,
  val strength: String? = null,
  val form: MedicationForm,
  val unit: String,
  val replacementAmountsByTime: Map<LocalTime, Amount>? = null,
)

sealed interface RestoreMedicationResult {
  data object MissingSchedule : RestoreMedicationResult

  data class AsNeeded(val medication: Medication) : RestoreMedicationResult

  data class Scheduled(
    val medication: Medication,
    val schedule: Schedule,
    val reminderScheduled: Boolean,
  ) : RestoreMedicationResult
}

class MedicationRepository(
  private val medicationDao: MedicationDao,
  private val scheduleVersioning: ScheduleVersioning,
  private val intakeDao: IntakeDao,
  private val transactionRunner: TransactionRunner,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
) {
  suspend fun add(medication: Medication): Medication {
    val id = medicationDao.insert(medication.copy(id = 0).toEntity())
    return medication.copy(id = id)
  }

  suspend fun getById(id: Long): Medication? = medicationDao.getById(id)?.toDomain()

  suspend fun getAll(): List<Medication> = medicationDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Medication>> =
    medicationDao.observeAll().map { entities -> entities.map { it.toDomain() } }

  fun observeActive(): Flow<List<Medication>> =
    medicationDao.observeActive().map { entities -> entities.map { it.toDomain() } }

  fun observeArchived(): Flow<List<Medication>> =
    medicationDao.observeArchived().map { entities -> entities.map { it.toDomain() } }

  suspend fun hasIntakes(medicationId: Long): Boolean =
    intakeDao.countForMedication(medicationId) > 0

  suspend fun updateDetails(
    medicationId: Long,
    details: MedicationDetailsUpdate,
  ): Medication {
    val (updated, rescheduleNeeded) = transactionRunner.runInTransaction {
      val existing = requireNotNull(medicationDao.getById(medicationId)) {
        "Medication $medicationId not found"
      }.toDomain()
      val candidate = existing.copy(
        name = details.name,
        strength = details.strength,
        form = details.form,
        unit = details.unit,
      )
      val unitChanged = candidate.unit != existing.unit
      var needsReschedule = false
      if (unitChanged) {
        require(intakeDao.countForMedication(medicationId) == 0) {
          "Medication unit cannot change once an intake is recorded"
        }
        needsReschedule = scheduleVersioning.replaceForUnitChange(
          medicationId = medicationId,
          replacementAmountsByTime = details.replacementAmountsByTime,
          now = clock.now(),
        )
      }
      medicationDao.updateDetails(
        id = medicationId,
        name = candidate.name,
        strength = candidate.strength,
        form = candidate.form,
        unit = candidate.unit,
      )
      candidate to needsReschedule
    }
    if (rescheduleNeeded) {
      reminderScheduler.reschedule()
    }
    return updated
  }

  suspend fun archive(medicationId: Long): Medication {
    val (archived, hadActiveSchedule) = transactionRunner.runInTransaction {
      val existing = requireNotNull(medicationDao.getById(medicationId)) {
        "Medication $medicationId not found"
      }.toDomain()
      if (existing.isArchived) {
        return@runInTransaction existing to false
      }
      val archivedAt = clock.now()
      medicationDao.updateArchivedAt(medicationId, archivedAt.toEpochMilliseconds())
      val closedSchedule = scheduleVersioning.closeActiveForArchive(medicationId, archivedAt)
      existing.copy(archivedAt = archivedAt) to closedSchedule
    }
    if (hadActiveSchedule) {
      reminderScheduler.reschedule()
    }
    return archived
  }

  suspend fun restore(medicationId: Long): RestoreMedicationResult {
    val (restored, restoredSchedule) = transactionRunner.runInTransaction {
      val existing = requireNotNull(medicationDao.getById(medicationId)) {
        "Medication $medicationId not found"
      }.toDomain()
      require(existing.isArchived) {
        "Medication $medicationId is not archived"
      }
      val copiedSchedule = if (existing.isAsNeeded) {
        null
      } else {
        scheduleVersioning.restoreArchived(medicationId, clock.now()) ?: return@runInTransaction null
      }
      medicationDao.updateArchivedAt(medicationId, null)
      existing.copy(archivedAt = null) to copiedSchedule
    } ?: return RestoreMedicationResult.MissingSchedule
    return if (restoredSchedule == null) {
      RestoreMedicationResult.AsNeeded(restored)
    } else {
      RestoreMedicationResult.Scheduled(restored, restoredSchedule, reminderScheduler.tryReschedule())
    }
  }

  suspend fun delete(medicationId: Long) {
    val hadActiveSchedule = transactionRunner.runInTransaction {
      requireNotNull(medicationDao.getById(medicationId)) {
        "Medication $medicationId not found"
      }
      check(intakeDao.countForMedication(medicationId) == 0) {
        "Medication with recorded intakes cannot be deleted"
      }
      val hadActive = scheduleVersioning.deleteForMedication(medicationId)
      medicationDao.deleteById(medicationId)
      hadActive
    }
    if (hadActiveSchedule) {
      reminderScheduler.reschedule()
    }
  }
}
