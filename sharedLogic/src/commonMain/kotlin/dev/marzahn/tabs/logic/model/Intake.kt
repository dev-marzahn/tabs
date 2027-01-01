package dev.marzahn.tabs.logic.model

import kotlin.time.Instant

sealed interface Intake {
  val id: Long
  val medicationId: Long
  val dose: DoseRef?
  val answersADose: Boolean get() = dose != null

  data class Taken(
    override val id: Long = 0,
    override val medicationId: Long,
    override val dose: DoseRef?,
    val takenAt: Instant,
    val amount: Amount,
    val recordedAt: Instant,
  ) : Intake

  data class Skipped(
    override val id: Long = 0,
    override val medicationId: Long,
    override val dose: DoseRef?,
    val skippedAt: Instant,
  ) : Intake
}
