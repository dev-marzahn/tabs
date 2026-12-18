package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.ScheduleDao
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
  private val intakeDao: IntakeDao,
  private val scheduleDao: ScheduleDao,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun record(
    intake: Intake,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Intake {
    val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
    val now = clock.now()
    val stamped = intake.withRecordedAt(now)
    validateDoseIntake(stamped, dose, timeZone, now)
    val id = intakeDao.upsertForDose(stamped.toEntity(), dose.toColumns())
    reminderScheduler.reschedule()
    return stamped.withId(id)
  }

  suspend fun recordTakenForDose(
    dose: DoseRef,
    medicationId: Long,
    amount: Amount,
    takenAt: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Intake.Taken {
    val now = clock.now()
    val intake = Intake.Taken(
      medicationId = medicationId,
      dose = dose,
      takenAt = takenAt,
      amount = amount,
      recordedAt = now,
    )
    val scheduleTime = validateDoseIntake(intake, dose, timeZone, now)
    require(scheduleTime.amount == amount) {
      "Intake amount must match the Dose's scheduled amount"
    }
    val id = intakeDao.upsertForDose(intake.toEntity(), dose.toColumns())
    reminderScheduler.reschedule()
    return intake.copy(id = id)
  }

  private suspend fun validateDoseIntake(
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
    val schedule = requireNotNull(scheduleDao.getById(dose.scheduleId)?.toDomain()) {
      "Schedule ${dose.scheduleId} not found"
    }
    require(schedule.medicationId == intake.medicationId) {
      "Dose does not belong to medication ${intake.medicationId}"
    }
    return requireNotNull(schedule.times.firstOrNull { it.time == dose.scheduledAt.time }) {
      "Dose time does not belong to schedule ${dose.scheduleId}"
    }
  }

  suspend fun recordAll(intakes: List<Intake>): List<Intake> {
    if (intakes.isEmpty()) return emptyList()
    val now = clock.now()
    val stamped = intakes.map { it.withRecordedAt(now) }
    val entries = stamped.map { intake ->
      val dose = requireNotNull(intake.dose) { "Intake must reference a Dose" }
      intake.toEntity() to dose.toColumns()
    }
    require(entries.mapTo(mutableSetOf()) { it.second }.size == entries.size) {
      "Duplicate DoseRef in batch"
    }
    val ids = intakeDao.upsertAllForDose(entries)
    reminderScheduler.reschedule()
    return stamped.zip(ids) { intake, id -> intake.withId(id) }
  }

  suspend fun clearForDose(dose: DoseRef) {
    intakeDao.deleteForDose(dose.scheduleId, dose.scheduledAt.toString())
    reminderScheduler.reschedule()
  }

  suspend fun deleteById(id: Long) {
    val existing = intakeDao.getById(id) ?: return
    intakeDao.deleteById(id)
    if (existing.dose != null) {
      reminderScheduler.reschedule()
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

private fun Intake.withId(id: Long): Intake =
  when (this) {
    is Intake.Taken -> copy(id = id)
    is Intake.Skipped -> copy(id = id)
  }

private fun Intake.withRecordedAt(recordedAt: Instant): Intake =
  when (this) {
    is Intake.Taken -> copy(recordedAt = recordedAt)
    is Intake.Skipped -> this
  }
