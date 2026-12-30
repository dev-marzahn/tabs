package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.requireMedication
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

internal suspend fun writeMedicationDetails(
  medicationDao: MedicationDao,
  intakeDao: IntakeDao,
  stockDao: StockDao,
  existing: Medication,
  details: MedicationDetailsUpdate,
): Medication {
  val updated = existing.copy(
    name = details.name,
    strength = details.strength,
    form = details.form,
    unit = details.unit,
  )
  if (updated.unit != existing.unit) {
    require(intakeDao.countForMedication(existing.id) == 0) {
      "Medication unit cannot change once an intake is recorded"
    }
    stockDao.deleteForMedication(existing.id)
  }
  medicationDao.updateDetails(
    id = existing.id,
    name = updated.name,
    strength = updated.strength,
    form = updated.form,
    unit = updated.unit,
  )
  return updated
}

data class MedicationWithActiveSchedule(val medication: Medication, val schedule: Schedule?)

data class ArchivedMedication(val medication: Medication, val remindersUpdated: Boolean)

data class DeletedMedication(val remindersUpdated: Boolean)

sealed interface RestoreMedicationResult {
  data object MissingSchedule : RestoreMedicationResult

  data class AsNeeded(val medication: Medication) : RestoreMedicationResult

  data class Scheduled(
    val medication: Medication,
    val schedule: Schedule,
    val reminderScheduled: Boolean,
  ) : RestoreMedicationResult
}

@Suppress("LongParameterList")
class MedicationRepository(
  private val medicationDao: MedicationDao,
  private val stockDao: StockDao,
  private val scheduleVersioning: ScheduleVersioning,
  private val intakeDao: IntakeDao,
  private val transactionRunner: TransactionRunner,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
) {
  suspend fun add(medication: Medication): Medication {
    val entity = medication.copy(id = 0).toEntity()
    val id = transactionRunner.runInTransaction { medicationDao.insert(entity) }
    return medication.copy(id = id)
  }

  suspend fun getById(id: Long): Medication? = medicationDao.getById(id)?.toDomain()

  suspend fun getAll(): List<Medication> = medicationDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Medication>> =
    medicationDao.observeAll().map { entities -> entities.map { it.toDomain() } }

  val medicationsWithActiveSchedules: Flow<List<MedicationWithActiveSchedule>>
    get() = medicationDao.observeWithSchedules().map { rows ->
      rows.map { row ->
        val active = row.schedules.singleOrNull { it.schedule.effectiveUntilEpochMillis == null }
        MedicationWithActiveSchedule(row.medication.toDomain(), active?.toDomain())
      }
    }

  fun observeActive(): Flow<List<Medication>> =
    medicationDao.observeActive().map { entities -> entities.map { it.toDomain() } }

  fun observeArchived(): Flow<List<Medication>> =
    medicationDao.observeArchived().map { entities -> entities.map { it.toDomain() } }

  suspend fun hasIntakes(medicationId: Long): Boolean =
    intakeDao.countForMedication(medicationId) > 0

  suspend fun updateDetails(
    medicationId: Long,
    details: MedicationDetailsUpdate,
  ): Medication = finishingWithoutCaller {
    val (updated, rescheduleNeeded) = transactionRunner.runInTransaction {
      val existing = medicationDao.requireMedication(medicationId)
      val updated = writeMedicationDetails(medicationDao, intakeDao, stockDao, existing, details)
      val needsReschedule = updated.unit != existing.unit &&
        scheduleVersioning.replaceForUnitChange(
          medicationId = medicationId,
          previousUnit = existing.unit,
          replacementAmountsByTime = details.replacementAmountsByTime,
          now = clock.now(),
        )
      updated to needsReschedule
    }
    if (rescheduleNeeded) {
      reminderScheduler.reschedule()
    }
    updated
  }

  suspend fun archive(medicationId: Long): ArchivedMedication = finishingWithoutCaller {
    val (archived, hadActiveSchedule) = transactionRunner.runInTransaction {
      val existing = medicationDao.requireMedication(medicationId)
      if (existing.isArchived) {
        return@runInTransaction existing to false
      }
      val archivedAt = clock.now()
      medicationDao.updateArchivedAt(medicationId, archivedAt.toEpochMilliseconds())
      val closedSchedule = scheduleVersioning.closeActiveForArchive(medicationId, archivedAt)
      existing.copy(archivedAt = archivedAt) to closedSchedule
    }
    ArchivedMedication(archived, reminderScheduler.rescheduleIf(hadActiveSchedule))
  }

  suspend fun restore(medicationId: Long): RestoreMedicationResult = finishingWithoutCaller {
    val (restored, restoredSchedule) = transactionRunner.runInTransaction {
      val existing = medicationDao.requireMedication(medicationId)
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
    } ?: return@finishingWithoutCaller RestoreMedicationResult.MissingSchedule
    if (restoredSchedule == null) {
      RestoreMedicationResult.AsNeeded(restored)
    } else {
      RestoreMedicationResult.Scheduled(restored, restoredSchedule, reminderScheduler.tryReschedule())
    }
  }

  suspend fun delete(medicationId: Long): DeletedMedication = finishingWithoutCaller {
    val hadActiveSchedule = transactionRunner.runInTransaction {
      medicationDao.requireMedication(medicationId)
      check(intakeDao.countForMedication(medicationId) == 0) {
        "Medication with recorded intakes cannot be deleted"
      }
      val hadActive = scheduleVersioning.deleteForMedication(medicationId)
      medicationDao.deleteById(medicationId)
      hadActive
    }
    DeletedMedication(reminderScheduler.rescheduleIf(hadActiveSchedule))
  }
}

private suspend fun ReminderScheduler.rescheduleIf(remindersChanged: Boolean): Boolean =
  !remindersChanged || tryReschedule()
