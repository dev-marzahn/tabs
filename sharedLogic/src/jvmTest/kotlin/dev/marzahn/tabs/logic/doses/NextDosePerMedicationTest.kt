package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.test.FakeClock
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class NextDosePerMedicationTest {
  private val utc = TimeZone.UTC
  private val london = TimeZone.of("Europe/London")

  private fun withHarness(
    now: Instant,
    timeZone: TimeZone = utc,
    block: suspend Harness.() -> Unit,
  ) = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(now)
      val scheduler = FakeReminderScheduler()
      val timeZoneProvider = TimeZoneProvider { timeZone }
      val tx = RoomTransactionRunner(db)
      val versioning = ScheduleVersioning(db.scheduleDao())
      val schedules = ScheduleRepository(
        db.scheduleDao(),
        versioning,
        db.medicationDao(),
        tx,
        scheduler,
        clock,
        timeZoneProvider,
      )
      val medications =
        MedicationRepository(db.medicationDao(), db.stockDao(), versioning, db.intakeDao(), tx, scheduler, clock)
      val intakes = IntakeRepository(tx, db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
      val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
      Harness(medications, schedules, intakes, doses).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun nextDosePerMedicationAfterResolvesDstSpringForwardGapToFirstMinuteAfterGap() = withHarness(
    now = Instant.parse("2026-03-28T10:00:00Z"),
    timeZone = london,
  ) {
    val med = medications.add(Medication(name = "Nightly", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(1, 30), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 28),
    )

    val next = doses.nextDosePerMedicationAfter(
      date = LocalDate(2026, 3, 28),
      from = Instant.parse("2026-03-28T10:00:00Z"),
      timeZone = london,
    )

    assertEquals(1, next.size)
    assertEquals(LocalDateTime(2026, 3, 29, 1, 30), next.single().scheduledAt)
    assertEquals(Instant.parse("2026-03-29T01:00:00Z"), next.single().fireAt)
  }

  @Test
  fun nextDosePerMedicationAfterSkipsEarlyAnsweredDoseAndPicksEarliestAcrossSchedules() = withHarness(
    now = Instant.parse("2026-05-01T10:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val morning = schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(20, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val tomorrowMorningRef = doses.dueAt(Instant.parse("2026-05-02T08:00:00Z"), utc).single().ref
    assertEquals(morning.id, tomorrowMorningRef.scheduleId)
    intakes.record(
      Intake.Skipped(
        medicationId = med.id,
        dose = tomorrowMorningRef,
        skippedAt = Instant.parse("2026-05-01T10:00:00Z"),
      ),
    )

    val next = doses.nextDosePerMedicationAfter(
      date = LocalDate(2026, 5, 1),
      from = Instant.parse("2026-05-01T10:00:00Z"),
      timeZone = utc,
    )

    assertEquals(1, next.size)
    assertEquals(LocalDateTime(2026, 5, 2, 20, 0), next.single().scheduledAt)
  }

  @Test
  fun nextDoseForReturnsEarliestUpcomingDoseTodayOrLaterForThatMedicationOnly() = withHarness(
    now = Instant.parse("2026-05-01T10:00:00Z"),
  ) {
    val target = medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))
    val other = medications.add(Medication(name = "OtherMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = other.id,
      times = listOf(ScheduleTime(LocalTime(11, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    schedules.add(
      medicationId = target.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(21, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val todayEvening = doses.nextDoseFor(target.id, Instant.parse("2026-05-01T10:00:00Z"), utc)
    assertEquals(LocalDateTime(2026, 5, 1, 21, 0), todayEvening?.scheduledAt)
    assertEquals(target.id, todayEvening?.medication?.id)

    val tomorrowMorning = doses.nextDoseFor(target.id, Instant.parse("2026-05-01T22:00:00Z"), utc)
    assertEquals(LocalDateTime(2026, 5, 2, 8, 0), tomorrowMorning?.scheduledAt)
  }

  @Test
  fun nextDoseForReturnsNullWhenMedicationMissingOrEnded() = withHarness(
    now = Instant.parse("2026-05-02T10:00:00Z"),
  ) {
    assertNull(doses.nextDoseFor(999L, Instant.parse("2026-05-02T10:00:00Z"), utc))

    val ended = medications.add(Medication(name = "EndedMed", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = ended.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
      endDate = LocalDate(2026, 5, 1),
    )
    assertNull(doses.nextDoseFor(ended.id, Instant.parse("2026-05-02T10:00:00Z"), utc))
  }

  private class Harness(
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
  )
}
