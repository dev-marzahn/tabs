package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.requireMedication
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.startOfDay
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.countedAgainstStock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

data class UnscheduledIntakeEntry(
  val amount: Amount,
  val takenAt: Instant,
  val recordedAt: Instant,
  val timeZone: TimeZone,
)

class UnscheduledIntakeRepository(
  private val intakeDao: IntakeDao,
  private val medicationDao: MedicationDao,
  private val transactionRunner: TransactionRunner,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun record(
    medicationId: Long,
    entry: UnscheduledIntakeEntry,
    expectedMedication: Medication? = null,
  ): Intake.Taken = transactionRunner.runInTransaction {
    validateUnscheduledTime(entry.takenAt, clock.now(), entry.timeZone)
    val medication = medicationDao.requireMedication(medicationId)
    require(expectedMedication == null || medication == expectedMedication)
    require(!medication.isArchived) {
      "Cannot record an unscheduled intake for an archived medication"
    }
    val intake = Intake.Taken(
      medicationId = medicationId,
      dose = null,
      takenAt = entry.takenAt,
      amount = entry.amount,
      recordedAt = entry.recordedAt,
    )
    val id = intakeDao.insert(intakeDao.countedAgainstStock(intake.toEntity(), previous = null))
    intake.copy(id = id)
  }

  suspend fun update(
    id: Long,
    entry: UnscheduledIntakeEntry,
  ): Intake.Taken = transactionRunner.runInTransaction {
    val previous = requireNotNull(intakeDao.getById(id)) {
      "Intake $id not found"
    }
    val existing = previous.toDomain()
    require(existing is Intake.Taken && existing.dose == null) {
      "Only an unscheduled intake can be updated"
    }
    val now = clock.now()
    validateUnscheduledTime(existing.takenAt, now, entry.timeZone)
    validateUnscheduledTime(entry.takenAt, now, entry.timeZone)
    val updated = existing.copy(amount = entry.amount, takenAt = entry.takenAt, recordedAt = entry.recordedAt)
    intakeDao.update(intakeDao.countedAgainstStock(updated.toEntity(), previous))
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

  suspend fun earliestTakenAt(): Instant? =
    intakeDao.getEarliestUnscheduledEpochMillis()?.let(Instant::fromEpochMilliseconds)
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
