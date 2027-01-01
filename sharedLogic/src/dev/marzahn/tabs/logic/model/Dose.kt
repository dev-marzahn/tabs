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
  val missedAt: Instant,
) {
  val ref: DoseRef
    get() = DoseRef(scheduleId = scheduleId, scheduledAt = scheduledAt)

  fun isStillDueAt(now: Instant): Boolean = now < missedAt
}

sealed interface DoseState {
  data object Upcoming : DoseState
  data object Due : DoseState
  data object Missed : DoseState
  data class Taken(val intake: Intake.Taken) : DoseState
  data class Skipped(val intake: Intake.Skipped) : DoseState
}

data class DoseStatus(
  val dose: Dose,
  val intake: Intake?,
) {
  fun isStillDueAt(now: Instant): Boolean = intake == null && dose.isStillDueAt(now)

  fun isDueAt(now: Instant): Boolean = isStillDueAt(now) && dose.fireAt <= now

  fun stateAt(now: Instant): DoseState =
    when (intake) {
      is Intake.Taken -> DoseState.Taken(intake)
      is Intake.Skipped -> DoseState.Skipped(intake)
      null -> when {
        now >= dose.missedAt -> DoseState.Missed
        now >= dose.fireAt -> DoseState.Due
        else -> DoseState.Upcoming
      }
    }
}

data class UnscheduledIntake(
  val intake: Intake.Taken,
  val medication: Medication,
)

data class DayLog(
  val doses: List<DoseStatus>,
  val unscheduledIntakes: List<UnscheduledIntake>,
)

data class MedicationAdherence(
  val medication: Medication,
  val taken: Int,
  val skipped: Int,
  val missed: Int,
) {
  val countable: Int
    get() = taken + skipped + missed

  init {
    require(taken >= 0) { "Taken count must not be negative" }
    require(skipped >= 0) { "Skipped count must not be negative" }
    require(missed >= 0) { "Missed count must not be negative" }
  }
}

data class MedicationAdherencePair(
  val medication: Medication,
  val shortWindow: MedicationAdherence,
  val longWindow: MedicationAdherence,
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
