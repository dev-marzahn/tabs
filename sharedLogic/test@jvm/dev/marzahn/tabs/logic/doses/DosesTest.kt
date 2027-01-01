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
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class DosesTest {
  private val utc = TimeZone.UTC
  private val london = TimeZone.of("Europe/London")
  private val newYork = TimeZone.of("America/New_York")
  private val tokyo = TimeZone.of("Asia/Tokyo")

  private fun withHarness(
    now: Instant = Instant.parse("2026-05-01T06:00:00Z"),
    timeZone: TimeZone = utc,
    block: suspend TestHarness.() -> Unit,
  ) = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      val clock = FakeClock(now)
      val scheduler = FakeReminderScheduler()
      var currentZone = timeZone
      val timeZoneProvider = TimeZoneProvider { currentZone }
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
      TestHarness(
        clock = clock,
        scheduler = scheduler,
        medications = medications,
        schedules = schedules,
        intakes = intakes,
        doses = doses,
        setTimeZone = { currentZone = it },
      ).block()
    } finally {
      db.close()
    }
  }

  @Test
  fun dailyPatternListsDueDosesAndNextReminderWithExactAmounts() = withHarness(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Aspirin", strength = "75 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val morning = doses.dueAt(Instant.parse("2026-05-01T08:00:00Z"), utc)
    assertEquals(1, morning.size)
    assertEquals(Amount.parse("0.5"), morning.single().amount)

    val next = assertNotNull(doses.nextReminder(from = Instant.parse("2026-05-01T08:01:00Z"), timeZone = utc))
    assertEquals(LocalDateTime(2026, 5, 1, 20, 0), next.dueAt)
    assertEquals(Amount.parse("1"), next.doses.single().amount)
  }

  @Test
  fun chosenWeekdaysPatternMatchesOnlySelectedDays() = withHarness(
    now = Instant.parse("2026-05-01T00:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Vitamin D", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
      startDate = LocalDate(2026, 5, 1),
    )

    assertEquals(1, doses.dueAt(Instant.parse("2026-05-01T09:00:00Z"), utc).size)
    assertTrue(doses.dueAt(Instant.parse("2026-05-02T09:00:00Z"), utc).isEmpty())
    assertTrue(doses.dueAt(Instant.parse("2026-05-03T09:00:00Z"), utc).isEmpty())

    val afterFriday = assertNotNull(doses.nextReminder(from = Instant.parse("2026-05-01T10:00:00Z"), timeZone = utc))
    assertEquals(LocalDateTime(2026, 5, 4, 9, 0), afterFriday.dueAt)
  }

  @Test
  fun everyNDaysPatternCountsFromStartDate() = withHarness(
    now = Instant.parse("2026-05-01T00:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "B12", form = MedicationForm.Injection, unit = "injection"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(10, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(intervalDays = 3),
      startDate = LocalDate(2026, 5, 1),
    )

    assertEquals(1, doses.dueAt(Instant.parse("2026-05-01T10:00:00Z"), utc).size)
    assertTrue(doses.dueAt(Instant.parse("2026-05-02T10:00:00Z"), utc).isEmpty())
    assertTrue(doses.dueAt(Instant.parse("2026-05-03T10:00:00Z"), utc).isEmpty())
    assertEquals(1, doses.dueAt(Instant.parse("2026-05-04T10:00:00Z"), utc).size)

    val next = assertNotNull(doses.nextReminder(from = Instant.parse("2026-05-02T00:00:00Z"), timeZone = utc))
    assertEquals(LocalDateTime(2026, 5, 4, 10, 0), next.dueAt)
  }

  @Test
  fun startDateEndDateAndEffectiveFromBoundDoses() = withHarness(
    now = Instant.parse("2026-05-05T10:00:00Z"),
  ) {
    val med = medications.add(
      Medication(name = "Course", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 5),
      endDate = LocalDate(2026, 5, 6),
    )

    assertTrue(doses.dueAt(Instant.parse("2026-05-04T20:00:00Z"), utc).isEmpty())
    assertTrue(doses.dueAt(Instant.parse("2026-05-05T08:00:00Z"), utc).isEmpty())
    assertEquals(1, doses.dueAt(Instant.parse("2026-05-05T20:00:00Z"), utc).size)
    assertEquals(1, doses.dueAt(Instant.parse("2026-05-06T08:00:00Z"), utc).size)
    assertEquals(1, doses.dueAt(Instant.parse("2026-05-06T20:00:00Z"), utc).size)
    assertTrue(doses.dueAt(Instant.parse("2026-05-07T08:00:00Z"), utc).isEmpty())
    assertNull(doses.nextReminder(from = Instant.parse("2026-05-06T20:01:00Z"), timeZone = utc))
  }

  @Test
  fun groupsDosesDueAtTheSameMinuteIntoOneReminder() = withHarness(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val first = medications.add(Medication(name = "Beta", form = MedicationForm.Tablet, unit = "tablet"))
    val second = medications.add(Medication(name = "Alpha", form = MedicationForm.Liquid, unit = "ml"))
    val firstSchedule = schedules.add(
      medicationId = first.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("0.25"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    schedules.add(
      medicationId = second.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("2.50"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )

    val reminder = assertNotNull(doses.nextReminder(from = Instant.parse("2026-05-01T07:00:00Z"), timeZone = utc))
    assertEquals(LocalDateTime(2026, 5, 1, 8, 0), reminder.dueAt)
    assertEquals(listOf("Alpha", "Beta"), reminder.doses.map { it.medication.name })

    val firstDose = reminder.doses.first { it.scheduleId == firstSchedule.id }
    clock.current = Instant.parse("2026-05-01T07:55:00Z")
    intakes.record(
      Intake.Taken(
        medicationId = first.id,
        dose = firstDose.ref,
        takenAt = Instant.parse("2026-05-01T07:55:00Z"),
        amount = Amount.parse("0.25"),
        recordedAt = clock.current,
      ),
    )

    val remaining = assertNotNull(doses.nextReminder(from = Instant.parse("2026-05-01T07:56:00Z"), timeZone = utc))
    assertEquals(listOf("Alpha"), remaining.doses.map { it.medication.name })
  }

  @Test
  fun dstSpringForwardGapFiresAtFirstMinuteAfterGapAndKeepsDistinctScheduleKeys() = withHarness(
    now = Instant.parse("2026-03-07T00:00:00Z"),
    timeZone = newYork,
  ) {
    val med = medications.add(Medication(name = "Spring Med", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(2, 30), Amount.parse("0.5")),
        ScheduleTime(LocalTime(3, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 8),
    )

    val threeAmEdt = Instant.parse("2026-03-08T07:00:00Z")
    val reminder = assertNotNull(doses.nextReminder(from = Instant.parse("2026-03-08T05:00:00Z"), timeZone = newYork))
    assertEquals(LocalDateTime(2026, 3, 8, 3, 0), reminder.dueAt)
    assertEquals(threeAmEdt, reminder.fireAt)
    assertEquals(
      listOf(LocalDateTime(2026, 3, 8, 2, 30), LocalDateTime(2026, 3, 8, 3, 0)),
      reminder.doses.map { it.scheduledAt },
    )

    val gapDose = reminder.doses[0]
    val boundaryDose = reminder.doses[1]
    clock.current = threeAmEdt

    intakes.record(
      Intake.Taken(
        medicationId = med.id,
        dose = gapDose.ref,
        takenAt = threeAmEdt,
        amount = gapDose.amount,
        recordedAt = threeAmEdt,
      ),
    )

    val stillDue = doses.dueAt(threeAmEdt, newYork)
    assertEquals(listOf(boundaryDose.scheduledAt), stillDue.map { it.scheduledAt })

    intakes.record(
      Intake.Taken(
        medicationId = med.id,
        dose = boundaryDose.ref,
        takenAt = threeAmEdt,
        amount = boundaryDose.amount,
        recordedAt = threeAmEdt,
      ),
    )

    assertTrue(doses.dueAt(threeAmEdt, newYork).isEmpty())
    assertEquals(2, intakes.getAll().size)
    assertNotNull(intakes.getForDose(gapDose.ref))
    assertNotNull(intakes.getForDose(boundaryDose.ref))
  }

  @Test
  fun dstFallBackRepeatFiresOnlyOnce() = withHarness(
    now = Instant.parse("2026-10-24T00:00:00Z"),
    timeZone = london,
  ) {
    val med = medications.add(Medication(name = "Night Med", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(1, 30), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 10, 25),
    )

    val first = assertNotNull(doses.nextReminder(from = Instant.parse("2026-10-25T00:00:00Z"), timeZone = london))
    assertEquals(LocalDateTime(2026, 10, 25, 1, 30), first.dueAt)
    assertEquals(Instant.parse("2026-10-25T00:30:00Z"), first.fireAt)

    val afterFirstOccurrence = assertNotNull(
      doses.nextReminder(from = Instant.parse("2026-10-25T00:31:00Z"), timeZone = london),
    )
    assertEquals(LocalDateTime(2026, 10, 26, 1, 30), afterFirstOccurrence.dueAt)
  }

  @Test
  fun timeZoneChangeKeepsLocalClockTime() = withHarness(
    now = Instant.parse("2026-06-01T00:00:00Z"),
    timeZone = london,
  ) {
    val med = medications.add(Medication(name = "Morning", form = MedicationForm.Tablet, unit = "tablet"))
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 6, 1),
    )

    val inLondon = assertNotNull(doses.nextReminder(from = Instant.parse("2026-06-02T00:00:00Z"), timeZone = london))
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0), inLondon.dueAt)
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0).toInstant(london), inLondon.fireAt)

    setTimeZone(newYork)
    val inNewYork = assertNotNull(doses.nextReminder(from = Instant.parse("2026-06-02T05:00:00Z")))
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0), inNewYork.dueAt)
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0).toInstant(newYork), inNewYork.fireAt)

    setTimeZone(tokyo)
    val inTokyo = assertNotNull(doses.nextReminder(from = Instant.parse("2026-06-01T20:00:00Z")))
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0), inTokyo.dueAt)
    assertEquals(LocalDateTime(2026, 6, 2, 8, 0).toInstant(tokyo), inTokyo.fireAt)
  }

  @Test
  fun forDateIncludesAnsweredAndUnansweredDosesInTimeOrder() = withHarness(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val med = medications.add(Medication(name = "Daily", form = MedicationForm.Tablet, unit = "tablet"))
    val schedule = schedules.add(
      medicationId = med.id,
      times = listOf(
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val morningRef = doses.dueAt(Instant.parse("2026-05-01T08:00:00Z"), utc).single().ref
    assertEquals(schedule.id, morningRef.scheduleId)
    intakes.record(
      Intake.Skipped(
        medicationId = med.id,
        dose = morningRef,
        skippedAt = Instant.parse("2026-05-01T08:05:00Z"),
      ),
    )

    val dayStatuses = doses.forDate(LocalDate(2026, 5, 1), utc)
    assertEquals(2, dayStatuses.size)
    assertEquals(LocalDateTime(2026, 5, 1, 8, 0), dayStatuses[0].dose.scheduledAt)
    assertTrue(dayStatuses[0].intake is Intake.Skipped)
    assertEquals(LocalDateTime(2026, 5, 1, 20, 0), dayStatuses[1].dose.scheduledAt)
    assertNull(dayStatuses[1].intake)
  }

  @Test
  fun statusesAtReturnsBothAnsweredAndUnansweredDosesAtTargetMinuteOnly() = withHarness(
    now = Instant.parse("2026-05-01T06:00:00Z"),
  ) {
    val first = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    val second = medications.add(
      Medication(name = "Sampline", strength = "5 mg", form = MedicationForm.Liquid, unit = "ml"),
    )
    schedules.add(
      medicationId = first.id,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    schedules.add(
      medicationId = second.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("2.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 5, 1),
    )
    val targetInstant = Instant.parse("2026-05-01T08:00:00Z")
    val firstRef = doses.dueAt(targetInstant, utc).first { it.medication.id == first.id }.ref
    clock.current = Instant.parse("2026-05-01T08:02:00Z")
    intakes.record(
      Intake.Taken(
        medicationId = first.id,
        dose = firstRef,
        takenAt = Instant.parse("2026-05-01T08:02:00Z"),
        amount = Amount.parse("0.5"),
        recordedAt = clock.current,
      ),
    )

    val statuses = doses.statusesAt(Instant.parse("2026-05-01T08:00:45Z"), utc)
    assertEquals(2, statuses.size)
    assertEquals(first.id, statuses[0].dose.medication.id)
    assertTrue(statuses[0].intake is Intake.Taken)
    assertEquals(second.id, statuses[1].dose.medication.id)
    assertNull(statuses[1].intake)
  }

  private class TestHarness(
    val clock: FakeClock,
    val scheduler: FakeReminderScheduler,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
    val setTimeZone: (TimeZone) -> Unit,
  )
}
