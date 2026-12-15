package dev.marzahn.tabs.logic.reminders

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class ReminderPolicyTest {
  @Test
  fun repeatingPhaseCapsToSilentWhenNextRepeatReachesOrPassesEveryMissedAt() {
    val missedAt = Instant.parse("2026-12-16T08:00:00Z")
    val stillDue = listOf(dose(missedAt = missedAt))

    val beforeMissed = ReminderPhase.Repeating(
      repeatsSent = 0,
      nextRepeatAt = Instant.parse("2026-12-16T07:59:00Z"),
    )
    assertEquals(beforeMissed, beforeMissed.cappedByMissedAt(stillDue))

    val atMissed = ReminderPhase.Repeating(
      repeatsSent = 0,
      nextRepeatAt = missedAt,
    )
    assertEquals(ReminderPhase.Silent, atMissed.cappedByMissedAt(stillDue))

    val afterMissed = ReminderPhase.Repeating(
      repeatsSent = 1,
      nextRepeatAt = Instant.parse("2026-12-16T08:05:00Z"),
    )
    assertEquals(ReminderPhase.Silent, afterMissed.cappedByMissedAt(stillDue))
  }

  @Test
  fun repeatingPhaseStaysRepeatingWhileAnyDoseInGroupRemainsDueAtNextRepeat() {
    val stillDue = listOf(
      dose(id = 1L, missedAt = Instant.parse("2026-12-15T12:00:00Z")),
      dose(id = 2L, missedAt = Instant.parse("2026-12-16T00:00:00Z")),
    )
    val phase = ReminderPhase.Repeating(
      repeatsSent = 1,
      nextRepeatAt = Instant.parse("2026-12-15T12:00:00Z"),
    )

    assertEquals(phase, phase.cappedByMissedAt(stillDue))
    assertEquals(Instant.parse("2026-12-15T12:00:00Z"), stillDue.earliestMissedAt())
  }

  @Test
  fun reconcileDropsSnoozedPhaseWhenWakeReachesOrPassesEveryMissedAt() {
    val missedAt = Instant.parse("2026-12-16T08:00:00Z")
    val stillDue = listOf(dose(missedAt = missedAt))

    val beforeMissed = ReminderPhase.Snoozed(wakeAt = Instant.parse("2026-12-16T07:59:00Z"))
    assertEquals(beforeMissed, beforeMissed.reconcileWith(stillDue))

    val atMissed = ReminderPhase.Snoozed(wakeAt = missedAt)
    assertNull(atMissed.reconcileWith(stillDue))

    val afterMissed = ReminderPhase.Snoozed(wakeAt = Instant.parse("2026-12-16T08:05:00Z"))
    assertNull(afterMissed.reconcileWith(stillDue))
  }

  @Test
  fun reconcileCapsRepeatingAndKeepsSilent() {
    val missedAt = Instant.parse("2026-12-16T08:00:00Z")
    val stillDue = listOf(dose(missedAt = missedAt))

    val repeatingPastMissed = ReminderPhase.Repeating(
      repeatsSent = 0,
      nextRepeatAt = Instant.parse("2026-12-16T08:00:00Z"),
    )
    assertEquals(ReminderPhase.Silent, repeatingPastMissed.reconcileWith(stillDue))
    assertEquals(ReminderPhase.Silent, ReminderPhase.Silent.reconcileWith(stillDue))
  }

  private fun dose(
    id: Long = 1L,
    missedAt: Instant,
  ): Dose = Dose(
    medication = Medication(
      id = id,
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
    ),
    scheduleId = id,
    scheduledAt = LocalDateTime(2026, 12, 15, 20, 0),
    fireAt = Instant.parse("2026-12-15T20:00:00Z"),
    amount = Amount.parse("1"),
    missedAt = missedAt,
  )
}
