package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.startOfDay
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Intake
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class UnscheduledIntakeRepository(
  private val intakeDao: IntakeDao,
  private val medicationDao: MedicationDao,
  private val transactionRunner: TransactionRunner,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun record(
    medicationId: Long,
    amount: Amount,
    takenAt: Instant = clock.now(),
    timeZone: TimeZone = timeZoneProvider.current(),
    expectedMedication: dev.marzahn.tabs.logic.model.Medication? = null,
  ): Intake.Taken = transactionRunner.runInTransaction {
    val now = clock.now()
    validateUnscheduledTime(takenAt, now, timeZone)
    val medication = requireNotNull(medicationDao.getById(medicationId)) {
      "Medication $medicationId not found"
    }
    require(expectedMedication == null || medication.toDomain() == expectedMedication)
    require(medication.archivedAtEpochMillis == null) {
      "Cannot record an unscheduled intake for an archived medication"
    }
    val intake = Intake.Taken(
      medicationId = medicationId,
      dose = null,
      takenAt = takenAt,
      amount = amount,
      recordedAt = now,
    )
    val id = intakeDao.insert(intake.toEntity())
    intake.copy(id = id)
  }

  suspend fun update(
    id: Long,
    amount: Amount,
    takenAt: Instant,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): Intake.Taken = transactionRunner.runInTransaction {
    val existing = requireNotNull(intakeDao.getById(id)?.toDomain()) {
      "Intake $id not found"
    }
    require(existing is Intake.Taken && existing.dose == null) {
      "Only an unscheduled intake can be updated"
    }
    val now = clock.now()
    validateUnscheduledTime(existing.takenAt, now, timeZone)
    validateUnscheduledTime(takenAt, now, timeZone)
    val updated = existing.copy(amount = amount, takenAt = takenAt)
    intakeDao.update(updated.toEntity())
    updated
  }

  suspend fun delete(
    id: Long,
    timeZone: TimeZone = timeZoneProvider.current(),
  ) = transactionRunner.runInTransaction {
    val existing = intakeDao.getById(id)?.toDomain() ?: return@runInTransaction
    require(existing is Intake.Taken && existing.dose == null) {
      "Only an unscheduled intake can be deleted here"
    }
    validateUnscheduledTime(existing.takenAt, clock.now(), timeZone)
    intakeDao.deleteById(id)
  }

  suspend fun forDate(
    date: LocalDate,
    timeZone: TimeZone = timeZoneProvider.current(),
  ): List<Intake.Taken> {
    val startMillis = startOfDay(date, timeZone).toEpochMilliseconds()
    val endMillis = startOfDay(date.plus(1, DateTimeUnit.DAY), timeZone).toEpochMilliseconds()
    return intakeDao.getUnscheduledInRange(startMillis, endMillis)
      .mapNotNull { it.toDomain() as? Intake.Taken }
  }
}

private fun validateUnscheduledTime(
  takenAt: Instant,
  now: Instant,
  timeZone: TimeZone,
) {
  require(takenAt <= now) { "Unscheduled intake time must not be later than now" }
  val today = now.toLocalDateTime(timeZone).date
  val startOfToday = startOfDay(today, timeZone)
  require(takenAt >= startOfToday) {
    "Unscheduled intake time must not be before today's midnight"
  }
}
