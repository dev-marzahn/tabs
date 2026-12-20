package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseStatus
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class DoseStatusPredicateTest {
  private val fireAt = Instant.parse("2026-12-15T08:00:00Z")
  private val missedAt = Instant.parse("2026-12-15T12:00:00Z")
  private val sampleDose = Dose(
    medication = Medication(
      id = 1L,
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
    ),
    scheduleId = 1L,
    scheduledAt = LocalDateTime(2026, 12, 15, 8, 0),
    fireAt = fireAt,
    amount = Amount.parse("1"),
    missedAt = missedAt,
  )

  @Test
  fun unansweredDoseTransitionsAcrossFireAndMissedBoundaries() {
    val unanswered = DoseStatus(dose = sampleDose, intake = null)
    val beforeFire = Instant.parse("2026-12-15T07:59:59Z")
    val duringWindow = Instant.parse("2026-12-15T10:00:00Z")

    assertTrue(sampleDose.isStillDueAt(beforeFire))
    assertTrue(unanswered.isStillDueAt(beforeFire))
    assertFalse(unanswered.isDueAt(beforeFire))

    assertTrue(unanswered.isStillDueAt(fireAt))
    assertTrue(unanswered.isDueAt(fireAt))

    assertTrue(unanswered.isDueAt(duringWindow))

    assertFalse(sampleDose.isStillDueAt(missedAt))
    assertFalse(unanswered.isStillDueAt(missedAt))
    assertFalse(unanswered.isDueAt(missedAt))
  }

  @Test
  fun answeredDoseIsNeverStillDueOrDue() {
    val taken = DoseStatus(
      dose = sampleDose,
      intake = Intake.Taken(
        id = 1L,
        medicationId = sampleDose.medication.id,
        dose = sampleDose.ref,
        takenAt = fireAt,
        recordedAt = fireAt,
        amount = sampleDose.amount,
      ),
    )
    val skipped = DoseStatus(
      dose = sampleDose,
      intake = Intake.Skipped(
        id = 2L,
        medicationId = sampleDose.medication.id,
        dose = sampleDose.ref,
        skippedAt = fireAt,
      ),
    )

    assertFalse(taken.isStillDueAt(fireAt))
    assertFalse(taken.isDueAt(fireAt))
    assertFalse(skipped.isStillDueAt(fireAt))
    assertFalse(skipped.isDueAt(fireAt))
  }
}
