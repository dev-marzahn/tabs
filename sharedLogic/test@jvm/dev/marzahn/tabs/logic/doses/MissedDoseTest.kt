package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class MissedDoseTest {
  private val utc = TimeZone.UTC

  @Test
  fun onceADayDoseBecomesMissedAtMidnightForEveryDayPattern() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val patterns = listOf(
      DayPattern.Daily,
      DayPattern.Weekdays(setOf(DayOfWeek.FRIDAY)),
      DayPattern.EveryNDays(3),
    )
    for ((index, pattern) in patterns.withIndex()) {
      val med = medications.add(Medication(name = "Med $index", form = MedicationForm.Tablet, unit = "tablet"))
      schedules.add(
        medicationId = med.id,
        times = listOf(ScheduleTime(LocalTime(23, 30), Amount.parse("1"))),
        dayPattern = pattern,
        startDate = LocalDate(2026, 5, 1),
      )
    }

    val dayDoses = doses.forDate(LocalDate(2026, 5, 1), utc)
    assertEquals(3, dayDoses.size)
    val midnight = Instant.parse("2026-05-02T00:00:00Z")
    val beforeMidnight = Instant.parse("2026-05-01T23:59:59Z")
    for (status in dayDoses) {
      assertEquals(midnight, status.dose.missedAt)
      assertEquals(DoseState.Due, status.stateAt(beforeMidnight))
      assertEquals(DoseState.Missed, status.stateAt(midnight))
    }
  }

  @Test
  fun severalTimesADayDoseBecomesMissedAtNextDoseSameDayAndNextDay() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val dayDoses = doses.forDate(LocalDate(2026, 5, 1), utc)
    val morning = dayDoses[0]
    val evening = dayDoses[1]

    assertEquals(Instant.parse("2026-05-01T20:00:00Z"), morning.dose.missedAt)
    assertEquals(DoseState.Due, morning.stateAt(Instant.parse("2026-05-01T19:59:00Z")))
    assertEquals(DoseState.Missed, morning.stateAt(Instant.parse("2026-05-01T20:00:00Z")))

    assertEquals(Instant.parse("2026-05-02T08:00:00Z"), evening.dose.missedAt)
    assertEquals(DoseState.Due, evening.stateAt(Instant.parse("2026-05-02T07:59:00Z")))
    assertEquals(DoseState.Missed, evening.stateAt(Instant.parse("2026-05-02T08:00:00Z")))
  }

  @Test
  fun severalTimesADayLastDoseCapsAtEndOfNextDayWhenNextDayHasNoDoses() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val everyTwo = medications.add(Medication(name = "EveryTwo", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = everyTwo.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.EveryNDays(2),
      startDate = LocalDate(2026, 5, 1),
    )
    val monFri = medications.add(Medication(name = "MonFri", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = monFri.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
      startDate = LocalDate(2026, 5, 1),
    )
    val endingToday = medications.add(Medication(name = "Ending", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = endingToday.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
      endDate = LocalDate(2026, 5, 1),
    )

    val eveningDoses = doses.forDate(LocalDate(2026, 5, 1), utc)
      .filter { it.dose.scheduledAt.time == LocalTime(20, 0) }
    assertEquals(3, eveningDoses.size)
    val endOfNextDay = Instant.parse("2026-05-03T00:00:00Z")
    for (status in eveningDoses) {
      assertEquals(endOfNextDay, status.dose.missedAt)
    }
  }

  @Test
  fun missedDoseCanBeMarkedTakenAtEarlierRealTimeAndClearedBackToMissed() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-02T19:00:00Z")
    val evening = doses.forDate(LocalDate(2026, 5, 1), utc)[1]
    assertEquals(DoseState.Missed, evening.stateAt(clock.current))

    assertFailsWith<IllegalArgumentException> {
      intakes.recordTakenForDose(
        dose = evening.dose.ref,
        medicationId = med.id,
        amount = evening.dose.amount,
        takenAt = Instant.parse("2026-05-02T19:01:00Z"),
        recordedAt = clock.current,
      )
    }

    val realTime = Instant.parse("2026-05-01T21:10:00Z")
    intakes.recordTakenForDose(
      dose = evening.dose.ref,
      medicationId = med.id,
      amount = evening.dose.amount,
      takenAt = realTime,
      recordedAt = clock.current,
    )
    val afterMark = doses.forDate(LocalDate(2026, 5, 1), utc)[1]
    val takenState = afterMark.stateAt(clock.current) as DoseState.Taken
    assertEquals(realTime, takenState.intake.takenAt)

    intakes.clearForDose(evening.dose.ref)
    val afterClear = doses.forDate(LocalDate(2026, 5, 1), utc)[1]
    assertEquals(DoseState.Missed, afterClear.stateAt(clock.current))
  }

  @Test
  fun recordTakenForDoseRefusesPreDoseDayWrongMedicationAndWrongAmount() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val medA = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val medB = medications.add(Medication(name = "OtherMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = medA.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-02T10:00:00Z")
    val dose = doses.forDate(LocalDate(2026, 5, 1), utc).single().dose

    assertFailsWith<IllegalArgumentException> {
      intakes.recordTakenForDose(
        dose = dose.ref,
        medicationId = medA.id,
        amount = dose.amount,
        takenAt = Instant.parse("2026-04-30T23:59:59Z"),
        recordedAt = clock.current,
      )
    }
    assertFailsWith<IllegalArgumentException> {
      intakes.recordTakenForDose(
        dose = dose.ref,
        medicationId = medB.id,
        amount = dose.amount,
        takenAt = Instant.parse("2026-05-01T08:05:00Z"),
        recordedAt = clock.current,
      )
    }
    assertFailsWith<IllegalArgumentException> {
      intakes.recordTakenForDose(
        dose = dose.ref,
        medicationId = medA.id,
        amount = Amount.parse("2"),
        takenAt = Instant.parse("2026-05-01T08:05:00Z"),
        recordedAt = clock.current,
      )
    }
  }

  @Test
  fun recordRefusesPreDoseDayFutureTimeWrongMedicationAndUnknownSchedule() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val medA = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val medB = medications.add(Medication(name = "OtherMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = medA.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-01T10:00:00Z")
    val dose = doses.forDate(LocalDate(2026, 5, 1), utc).single().dose

    assertFailsWith<IllegalArgumentException> {
      intakes.record(
        Intake.Taken(
          medicationId = medA.id,
          dose = dose.ref,
          takenAt = Instant.parse("2026-04-30T23:59:59Z"),
          amount = dose.amount,
          recordedAt = clock.current,
        ),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      intakes.record(
        Intake.Taken(
          medicationId = medA.id,
          dose = dose.ref,
          takenAt = Instant.parse("2026-05-01T10:01:00Z"),
          amount = dose.amount,
          recordedAt = clock.current,
        ),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      intakes.record(
        Intake.Taken(
          medicationId = medB.id,
          dose = dose.ref,
          takenAt = Instant.parse("2026-05-01T08:05:00Z"),
          amount = dose.amount,
          recordedAt = clock.current,
        ),
      )
    }
    assertFailsWith<IllegalArgumentException> {
      intakes.record(
        Intake.Taken(
          medicationId = medA.id,
          dose = DoseRef(scheduleId = 999L, scheduledAt = dose.scheduledAt),
          takenAt = Instant.parse("2026-05-01T08:05:00Z"),
          amount = dose.amount,
          recordedAt = clock.current,
        ),
      )
    }
  }

  @Test
  fun stillDueBeforeAndNextMissedAtTrackYesterdayDueDosesUntilMissedAt() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val beforeMorning = Instant.parse("2026-05-02T07:50:00Z")
    val stillDue = doses.stillDueBefore(LocalDate(2026, 5, 2), now = beforeMorning, timeZone = utc)
    assertEquals(1, stillDue.size)
    assertEquals(LocalTime(20, 0), stillDue.single().dose.scheduledAt.time)
    assertEquals(
      Instant.parse("2026-05-02T08:00:00Z"),
      doses.nextMissedAt(from = beforeMorning, timeZone = utc),
    )

    val atMorning = Instant.parse("2026-05-02T08:00:00Z")
    assertTrue(doses.stillDueBefore(LocalDate(2026, 5, 2), now = atMorning, timeZone = utc).isEmpty())
    assertEquals(
      Instant.parse("2026-05-02T20:00:00Z"),
      doses.nextMissedAt(from = atMorning, timeZone = utc),
    )
    assertNull(doses.nextMissedAt(from = Instant.parse("2026-05-01T07:00:00Z"), timeZone = utc))
  }
}
