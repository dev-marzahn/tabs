package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toColumns
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.startOfDay
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

class IntakeRepository(
  private val transactionRunner: TransactionRunner,
  private val intakeDao: IntakeDao,
  private val scheduleDao: ScheduleDao,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun record(
    intake: Intake,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Intake = transactionRunner.runThenReschedule(reminderScheduler) {
    val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
    scheduleDao.validateDoseIntake(intake, dose, timeZone, clock.now())
    intake.withId(save(intake, dose))
  }

  @Suppress("LongParameterList")
  suspend fun recordTakenForDose(
    dose: DoseRef,
    medicationId: Long,
    amount: Amount,
    takenAt: Instant,
    recordedAt: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Intake.Taken = transactionRunner.runThenReschedule(reminderScheduler) {
    val intake = Intake.Taken(
      medicationId = medicationId,
      dose = dose,
      takenAt = takenAt,
      amount = amount,
      recordedAt = recordedAt,
    )
    val scheduleTime = scheduleDao.validateDoseIntake(intake, dose, timeZone, clock.now())
    require(scheduleTime.amount == amount) {
      "Intake amount must match the Dose's scheduled amount"
    }
    intake.copy(id = save(intake, dose))
  }

  private suspend fun save(intake: Intake, dose: DoseRef): Long =
    intakeDao.upsertForDose(intake.toEntity(), dose.toColumns())

  suspend fun recordAll(intakes: List<Intake>): List<Intake> {
    if (intakes.isEmpty()) return emptyList()
    val entries = intakes.map { intake ->
      val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
      intake.toEntity() to dose.toColumns()
    }
    require(entries.mapTo(mutableSetOf()) { it.second }.size == entries.size) {
      "Duplicate DoseRef in batch"
    }
    val ids = transactionRunner.runThenReschedule(reminderScheduler) { intakeDao.upsertAllForDose(entries) }
    return intakes.zip(ids) { intake, id -> intake.withId(id) }
  }

  suspend fun clearForDose(dose: DoseRef) = transactionRunner.runThenReschedule(reminderScheduler) {
    intakeDao.deleteForDose(dose.scheduleId, dose.scheduledAt.toString())
  }

  suspend fun deleteById(id: Long) {
    val existing = intakeDao.getById(id) ?: return
    finishingWithoutCaller {
      transactionRunner.runInTransaction { intakeDao.deleteById(id) }
      if (existing.dose != null) {
        reminderScheduler.reschedule()
      }
    }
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
}

private suspend fun ScheduleDao.validateDoseIntake(
  intake: Intake,
  dose: DoseRef,
  timeZone: TimeZone,
  now: Instant,
): ScheduleTime {
  if (intake is Intake.Taken) {
    require(intake.takenAt <= now) { "Intake time must not be later than now" }
    val doseDayStart = startOfDay(dose.scheduledAt.date, timeZone)
    require(intake.takenAt >= doseDayStart) { "Intake time must not be before the Dose's day" }
  }
  val schedule = requireNotNull(getById(dose.scheduleId)?.toDomain()) {
    "Schedule ${dose.scheduleId} not found"
  }
  require(schedule.medicationId == intake.medicationId) {
    "Dose does not belong to medication ${intake.medicationId}"
  }
  return requireNotNull(schedule.times.firstOrNull { it.time == dose.scheduledAt.time }) {
    "Dose time does not belong to schedule ${dose.scheduleId}"
  }
}

private fun Intake.withId(id: Long): Intake =
  when (this) {
    is Intake.Taken -> copy(id = id)
    is Intake.Skipped -> copy(id = id)
  }
