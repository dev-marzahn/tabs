package dev.marzahn.tabs.logic.model

import kotlinx.datetime.LocalDateTime
import kotlin.time.Instant

data class DoseRef(
  val scheduleId: Long,
  val scheduledAt: LocalDateTime,
)

data class Dose(
  val medication: Medication,
  val scheduleId: Long,
  val scheduledAt: LocalDateTime,
  val fireAt: Instant,
  val amount: Amount,
) {
  val ref: DoseRef
    get() = DoseRef(scheduleId = scheduleId, scheduledAt = scheduledAt)
}

data class DoseStatus(
  val dose: Dose,
  val intake: Intake?,
)

data class ReminderGroup(
  val dueAt: LocalDateTime,
  val fireAt: Instant,
  val doses: List<Dose>,
) {
  init {
    require(doses.isNotEmpty()) { "ReminderGroup must contain at least one Dose" }
  }
}
