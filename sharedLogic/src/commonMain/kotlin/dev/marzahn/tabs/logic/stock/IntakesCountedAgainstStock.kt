package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.doses.truncateToMinute
import dev.marzahn.tabs.logic.model.Intake
import kotlin.time.Instant

internal suspend fun IntakeDao.countedAgainstStock(
  entity: IntakeEntity,
  previous: IntakeEntity?,
): IntakeEntity {
  val intake = entity.toDomain() as? Intake.Taken ?: return entity
  val stockId = if (previous != null && (previous.toDomain() as? Intake.Taken)?.takenAt == intake.takenAt) {
    previous.stockId
  } else {
    getStock(intake.medicationId)?.takeIf { it.counts(intake) }?.id
  }
  return entity.copy(stockId = stockId)
}

private fun StockEntity.counts(intake: Intake.Taken): Boolean {
  val isTakenNow = intake.takenAt >= truncateToMinute(intake.recordedAt)
  val countedAt = Instant.fromEpochMilliseconds(countedAtEpochMillis)
  return isTakenNow || intake.takenAt >= truncateToMinute(countedAt)
}
