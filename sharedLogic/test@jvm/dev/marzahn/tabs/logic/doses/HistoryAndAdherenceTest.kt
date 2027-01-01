package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class HistoryAndAdherenceTest {
  private val utc = TimeZone.UTC

  @Test
  fun earliestDateReturnsNullWhenEmptyAndTracksFirstDoseOrUnscheduledIntake() = withLogicFixture(
    now = Instant.parse("2026-05-10T10:00:00Z"),
  ) {
    assertNull(history.earliestDate(utc))

    val futureMed = medications.add(Medication(name = "Future", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = futureMed.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 15),
    )
    assertNull(history.earliestDate(utc))

    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("1"), Instant.parse("2026-05-10T09:00:00Z"), clock.current, utc),
    )
    assertEquals(LocalDate(2026, 5, 10), history.earliestDate(utc))
  }

  @Test
  fun firstDayIsThatOfAnAnsweredDoseFromBeforeItsScheduleWasSavedButNeverADayToCome() = withLogicFixture(
    now = Instant.parse("2026-05-10T10:00:00Z"),
  ) {
    val examplin = addDailyTablet("Examplin")
    val scheduleId = schedules.getAll().single().id
    suspend fun skipDoseOn(day: LocalDate) {
      val dose = DoseRef(scheduleId, LocalDateTime(day, LocalTime(8, 0)))
      intakes.record(Intake.Skipped(medicationId = examplin.id, dose = dose, skippedAt = clock.current))
    }

    skipDoseOn(LocalDate(2026, 5, 11))
    assertNull(history.earliestDate(utc))

    skipDoseOn(LocalDate(2026, 5, 10))
    assertEquals(LocalDate(2026, 5, 10), history.earliestDate(utc))
  }

  @Test
  fun firstDayIsThatOfTheFirstDoseWithoutAnyIntakeAlsoOnceItsMedicationIsArchived() = withLogicFixture(
    now = Instant.parse("2026-05-03T06:00:00Z"),
  ) {
    val examplin = addDailyTablet("Examplin")
    clock.current = Instant.parse("2026-05-06T09:00:00Z")
    assertEquals(LocalDate(2026, 5, 3), history.earliestDate(utc))

    medications.archive(examplin.id)
    clock.current = Instant.parse("2026-05-20T09:00:00Z")
    addDailyTablet("Sampline")
    assertEquals(LocalDate(2026, 5, 3), history.earliestDate(utc))
  }

  @Test
  fun adherenceCountsTakenOutOfTakenSkippedMissedExcludesDueUpcomingArchivedAndAsNeeded() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val examplin = addDailyTablet("Examplin")
    val archivedMed = addDailyTablet("ArchivedMed")
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )

    val day1 = LocalDate(2026, 5, 1)
    for (offset in 0..4) {
      val day = day1.plus(offset, DateTimeUnit.DAY)
      clock.current = Instant.parse("${day}T08:05:00Z")
      val dose = doses.forDate(day, utc).first { it.dose.medication.id == examplin.id }
      intakes.recordTakenForDose(dose.dose.ref, examplin.id, Amount.parse("1"), clock.current, clock.current)
    }
    clock.current = Instant.parse("2026-05-06T08:05:00Z")
    val day6Dose = doses.forDate(LocalDate(2026, 5, 6), utc).first { it.dose.medication.id == examplin.id }
    intakes.record(Intake.Skipped(medicationId = examplin.id, dose = day6Dose.dose.ref, skippedAt = clock.current))
    unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("2"), Instant.parse("2026-05-06T07:30:00Z"), clock.current, utc),
    )
    medications.archive(archivedMed.id)

    clock.current = Instant.parse("2026-05-08T09:00:00Z")
    val windows = history.adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
    assertEquals(listOf("Examplin"), windows.map { it.medication.name })
    val pair = windows.single()
    val stats = pair.shortWindow
    assertEquals(Triple(4, 1, 1), Triple(stats.taken, stats.skipped, stats.missed))
    assertEquals(6, stats.countable)

    val adherence30 = pair.longWindow
    assertEquals(Triple(5, 1, 1), Triple(adherence30.taken, adherence30.skipped, adherence30.missed))
    assertEquals(7, adherence30.countable)

    val day7Dose = doses.forDate(LocalDate(2026, 5, 7), utc).single()
    assertEquals(DoseState.Missed, day7Dose.stateAt(clock.current))
    intakes.recordTakenForDose(
      dose = day7Dose.dose.ref,
      medicationId = examplin.id,
      amount = Amount.parse("1"),
      takenAt = Instant.parse("2026-05-07T09:30:00Z"),
      recordedAt = clock.current,
    )
    val afterLateMark = history
      .adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
      .single()
      .shortWindow
    assertEquals(5, afterLateMark.taken)
    assertEquals(1, afterLateMark.skipped)
    assertEquals(0, afterLateMark.missed)
    assertEquals(6, afterLateMark.countable)
  }

  @Test
  fun adherenceCountsAcrossScheduleEditInsidePeriod() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val examplin = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val originalSchedule = schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-01T08:05:00Z")
    val day1Dose = doses.forDate(LocalDate(2026, 5, 1), utc).single()
    intakes.recordTakenForDose(day1Dose.dose.ref, examplin.id, Amount.parse("1"), clock.current, clock.current)

    clock.current = Instant.parse("2026-05-02T10:00:00Z")
    val day2Dose = doses.forDate(LocalDate(2026, 5, 2), utc).single()
    intakes.record(Intake.Skipped(medicationId = examplin.id, dose = day2Dose.dose.ref, skippedAt = clock.current))

    clock.current = Instant.parse("2026-05-03T12:00:00Z")
    schedules.edit(
      scheduleId = originalSchedule.id,
      times = listOf(ScheduleTime(LocalTime(20, 0), Amount.parse("2"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
      endDate = null,
    )

    clock.current = Instant.parse("2026-05-03T20:10:00Z")
    val day3EveningDose = doses
      .forDate(LocalDate(2026, 5, 3), utc)
      .single { it.dose.scheduledAt.time == LocalTime(20, 0) }
    intakes.recordTakenForDose(day3EveningDose.dose.ref, examplin.id, Amount.parse("2"), clock.current, clock.current)

    clock.current = Instant.parse("2026-05-05T10:00:00Z")
    val stats = history
      .adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
      .single()
      .shortWindow
    assertEquals(2, stats.taken)
    assertEquals(1, stats.skipped)
    assertEquals(2, stats.missed)
    assertEquals(5, stats.countable)
  }

  @Test
  fun adherenceExcludesArchivedMedicationAndCountsRestoredMedicationInsidePeriod() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val archived = medications.add(Medication(name = "ArchivedMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = archived.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val restored = medications.add(Medication(name = "RestoredMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = restored.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-01T08:05:00Z")
    for (status in doses.forDate(LocalDate(2026, 5, 1), utc)) {
      intakes.recordTakenForDose(
        status.dose.ref, status.dose.medication.id, Amount.parse("1"), clock.current, clock.current,
      )
    }

    clock.current = Instant.parse("2026-05-02T07:00:00Z")
    medications.archive(archived.id)
    medications.archive(restored.id)

    clock.current = Instant.parse("2026-05-05T07:00:00Z")
    medications.restore(restored.id)

    clock.current = Instant.parse("2026-05-06T09:00:00Z")
    val adherence = history.adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
    assertEquals(listOf("RestoredMed"), adherence.map { it.medication.name })
    val restoredStats = adherence.single().shortWindow
    assertEquals(1, restoredStats.taken)
    assertEquals(0, restoredStats.skipped)
    assertEquals(1, restoredStats.missed)
    assertEquals(2, restoredStats.countable)

    val day1Log = history.dayLog(LocalDate(2026, 5, 1), utc)
    assertEquals(setOf("ArchivedMed", "RestoredMed"), day1Log.doses.mapTo(mutableSetOf()) { it.dose.medication.name })
  }

  @Test
  fun adherenceIgnoresExtraUnscheduledIntakeOfScheduledMedication() = withLogicFixture(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val examplin = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    clock.current = Instant.parse("2026-05-01T11:00:00Z")
    unscheduled.record(examplin.id, UnscheduledIntakeEntry(Amount.parse("1"), clock.current, clock.current, utc))

    clock.current = Instant.parse("2026-05-02T07:00:00Z")
    val stats = history
      .adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
      .single()
      .shortWindow
    assertEquals(0, stats.taken)
    assertEquals(0, stats.skipped)
    assertEquals(1, stats.missed)
    assertEquals(1, stats.countable)
  }

  @Test
  fun adherenceReportsZeroCountableWhenOnlyUpcomingOrDueDosesExist() = withLogicFixture(
    now = Instant.parse("2026-05-10T07:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Fresh", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 10),
    )

    val stats = history
      .adherenceWindows(shortDays = 7, longDays = 30, now = clock.current, timeZone = utc)
      .single()
      .shortWindow
    assertEquals(0, stats.taken)
    assertEquals(0, stats.skipped)
    assertEquals(0, stats.missed)
    assertEquals(0, stats.countable)
    assertTrue(history.dayLog(LocalDate(2026, 5, 10), utc).doses.size == 1)
  }

  private suspend fun LogicFixture.addDailyTablet(name: String): Medication {
    val medication = medications.add(Medication(name = name, form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = medication.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    return medication
  }
}
