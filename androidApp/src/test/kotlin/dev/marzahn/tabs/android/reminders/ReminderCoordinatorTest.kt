package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReminderCoordinatorTest {
  private val utc = TimeZone.UTC

  @Test
  fun firesReminderRepeatsThreeTimesThenSchedulesNextDay() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.notifier.shown.size)
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      Instant.parse("2026-12-15T08:10:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:10:00Z")
    assertEquals(2, harness.notifier.shown.size)
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      Instant.parse("2026-12-15T08:20:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:20:00Z")
    assertEquals(3, harness.notifier.shown.size)
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      Instant.parse("2026-12-15T08:30:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:30:00Z")
    assertEquals(4, harness.notifier.shown.size)
    assertTrue(harness.notifier.shown.last().alert)
    assertIs<ReminderPhase.Silent>(harness.stateStore.reminders.single().phase)
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T00:00:00Z")
    assertEquals(listOf(LocalDateTime(2026, 12, 15, 8, 0)), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun takeAllRecordsTakenIntakesCancelsNotificationAndRepeats() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.addDailyMedication("Sampline", "5 mg/5 ml", LocalTime(8, 0), "2.5")

    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(2, harness.notifier.shown.last().group.doses.size)

    harness.clock.current = Instant.parse("2026-12-15T08:03:45Z")
    harness.coordinator.onTakeAll(dueAt)

    val intakes = harness.intakeRepository.getAll()
    assertEquals(2, intakes.size)
    assertTrue(intakes.all { it is Intake.Taken })
    assertTrue(
      intakes.all { (it as Intake.Taken).takenAt == Instant.parse("2026-12-15T08:03:00Z") },
    )
    assertTrue(
      intakes.all { (it as Intake.Taken).recordedAt == Instant.parse("2026-12-15T08:03:45Z") },
    )
    assertEquals(listOf(dueAt), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun skipAllRecordsSkippedIntakesCancelsNotificationAndRepeats() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.addDailyMedication("Sampline", "5 mg/5 ml", LocalTime(8, 0), "2.5")

    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    harness.clock.current = Instant.parse("2026-12-15T08:03:00Z")
    harness.coordinator.onSkipAll(dueAt)

    val intakes = harness.intakeRepository.getAll()
    assertEquals(2, intakes.size)
    assertTrue(intakes.all { it is Intake.Skipped })
    assertEquals(listOf(dueAt), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun snoozeReschedulesForFifteenMinutesWithThreeRepeatsFromThere() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")

    harness.clock.current = Instant.parse("2026-12-15T08:03:00Z")
    harness.coordinator.onSnooze(dueAt)

    assertEquals(listOf(dueAt), harness.notifier.cancelled)
    assertIs<ReminderPhase.Snoozed>(harness.stateStore.reminders.single().phase)
    assertEquals(
      Instant.parse("2026-12-15T08:18:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:18:00Z")
    assertTrue(harness.notifier.shown.last().snoozed)
    assertTrue(harness.notifier.shown.last().alert)
    assertEquals(
      Instant.parse("2026-12-15T08:28:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:28:00Z")
    assertEquals(
      Instant.parse("2026-12-15T08:38:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:38:00Z")
    assertEquals(
      Instant.parse("2026-12-15T08:48:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-15T08:48:00Z")
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.fireAlarmAt("2026-12-16T00:00:00Z")
    assertEquals(listOf(dueAt, dueAt), harness.notifier.cancelled)
    assertTrue(harness.stateStore.reminders.isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun swipingAwayReminderDropsStateRecordsNothingAndDoesNotRepostOnReschedule() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.notifier.shown.size)
    assertEquals(1, harness.stateStore.reminders.size)

    harness.clock.current = Instant.parse("2026-12-15T08:02:00Z")
    harness.coordinator.onDismissed(dueAt)

    assertTrue(harness.stateStore.reminders.isEmpty())
    assertTrue(harness.intakeRepository.getAll().isEmpty())
    assertEquals(
      Instant.parse("2026-12-16T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.coordinator.reschedule()
    assertEquals(1, harness.notifier.shown.size)
    assertTrue(harness.stateStore.reminders.isEmpty())
  }

  @Test
  fun answeringOneDoseInAppUpdatesNotificationSilentlyAndKeepsRepeats() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-15T07:50:00Z"))
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")
    harness.addDailyMedication("Sampline", "5 mg/5 ml", LocalTime(8, 0), "2.5")

    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    val firstDose = harness.notifier.shown.last().group.doses.first()

    harness.clock.current = Instant.parse("2026-12-15T08:04:00Z")
    harness.intakeRepository.record(
      Intake.Taken(
        medicationId = firstDose.medication.id,
        dose = firstDose.ref,
        takenAt = Instant.parse("2026-12-15T08:04:00Z"),
        amount = firstDose.amount,
        recordedAt = Instant.parse("2026-12-15T08:04:00Z"),
      ),
    )

    val latest = harness.notifier.shown.last()
    assertEquals(1, latest.group.doses.size)
    assertFalse(latest.alert)
    assertEquals(
      Instant.parse("2026-12-15T08:10:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun bootCompletedFiresMissedReminderFromTodayOnceAndReschedulesNext() = runBlocking {
    val harness = createHarness(Instant.parse("2026-12-14T07:50:00Z"))
    harness.addDailyMedication(
      name = "Examplin",
      strength = "10 mg",
      time = LocalTime(8, 0),
      amount = "1",
      startDate = LocalDate(2026, 12, 14),
    )

    harness.clock.current = Instant.parse("2026-12-15T09:15:00Z")
    harness.coordinator.onBootCompleted()

    assertEquals(1, harness.notifier.shown.size)
    assertEquals(LocalDateTime(2026, 12, 15, 8, 0), harness.notifier.shown.single().group.dueAt)
    assertTrue(harness.notifier.shown.single().alert)
    assertIs<ReminderPhase.Silent>(harness.stateStore.reminders.single().phase)
    assertEquals(
      Instant.parse("2026-12-16T00:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun timeZoneChangeReschedulesAlarmToNewLocalClock() = runBlocking {
    var currentZone: TimeZone = utc
    val harness = createHarness(
      initialNow = Instant.parse("2026-12-15T07:50:00Z"),
      zoneProvider = TimeZoneProvider { currentZone },
    )
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    assertEquals(
      Instant.parse("2026-12-15T08:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    currentZone = TimeZone.of("America/New_York")
    harness.coordinator.reschedule()

    assertEquals(
      Instant.parse("2026-12-15T13:00:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )
  }

  @Test
  fun eastwardTimeZoneChangeKeepsShowingReminderAndRepeats() = runBlocking {
    var currentZone: TimeZone = utc
    val harness = createHarness(
      initialNow = Instant.parse("2026-12-14T20:00:00Z"),
      zoneProvider = TimeZoneProvider { currentZone },
    )
    harness.addDailyMedication("Examplin", "10 mg", LocalTime(8, 0), "1")

    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    harness.fireAlarmAt("2026-12-15T08:00:00Z")
    assertEquals(1, harness.notifier.shown.size)

    harness.clock.current = Instant.parse("2026-12-15T08:05:00Z")
    currentZone = TimeZone.of("Europe/Amsterdam")
    harness.coordinator.reschedule()

    assertTrue(harness.notifier.cancelled.isEmpty())
    assertEquals(1, harness.stateStore.reminders.size)
    assertEquals(
      Instant.parse("2026-12-15T08:10:00Z").toEpochMilliseconds(),
      harness.alarmGateway.scheduledAlarm?.triggerAtMillis,
    )

    harness.coordinator.onTakeAll(dueAt)
    assertEquals(1, harness.intakeRepository.getAll().size)
    assertEquals(listOf(dueAt), harness.notifier.cancelled)
  }

  companion object {
    internal fun createHarness(
      initialNow: Instant,
      zoneProvider: TimeZoneProvider = TimeZoneProvider { TimeZone.UTC },
    ): TestHarness {
      val clock = FakeClock(initialNow)
      val stateStore = InMemoryReminderStateStore()
      val alarmGateway = FakeAlarmGateway()
      val notifier = FakeReminderNotifier()
      val medicationDao = FakeMedicationDao()
      val scheduleDao = FakeScheduleDao()
      val intakeDao = FakeIntakeDao()

      lateinit var coordinator: ReminderCoordinator
      lateinit var intakeRepository: IntakeRepository
      lateinit var doses: Doses

      coordinator = ReminderCoordinator(
        doses = lazy { doses },
        intakeRepository = lazy { intakeRepository },
        clock = clock,
        timeZoneProvider = zoneProvider,
        stateStore = stateStore,
        alarmGateway = alarmGateway,
        notifier = notifier,
      )
      val tx = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
      }
      val versioning = ScheduleVersioning(scheduleDao)
      val scheduleRepository = ScheduleRepository(
        scheduleDao,
        versioning,
        medicationDao,
        tx,
        coordinator,
        clock,
        zoneProvider,
      )
      val medicationRepository = MedicationRepository(
        medicationDao,
        versioning,
        intakeDao,
        tx,
        coordinator,
        clock,
      )
      intakeRepository = IntakeRepository(intakeDao, scheduleDao, coordinator, clock, zoneProvider)
      doses = Doses(medicationRepository, scheduleRepository, intakeRepository, clock, zoneProvider)

      return TestHarness(
        clock = clock,
        stateStore = stateStore,
        alarmGateway = alarmGateway,
        notifier = notifier,
        medicationRepository = medicationRepository,
        scheduleRepository = scheduleRepository,
        intakeRepository = intakeRepository,
        coordinator = coordinator,
      )
    }
  }

  internal class TestHarness(
    val clock: FakeClock,
    val stateStore: InMemoryReminderStateStore,
    val alarmGateway: FakeAlarmGateway,
    val notifier: FakeReminderNotifier,
    val medicationRepository: MedicationRepository,
    val scheduleRepository: ScheduleRepository,
    val intakeRepository: IntakeRepository,
    val coordinator: ReminderCoordinator,
  ) {
    suspend fun addDailyMedication(
      name: String,
      strength: String,
      time: LocalTime,
      amount: String,
      startDate: LocalDate = LocalDate(2026, 12, 15),
    ) {
      val medication = medicationRepository.add(
        Medication(
          name = name,
          strength = strength,
          form = MedicationForm.Tablet,
          unit = "tablet",
        ),
      )
      scheduleRepository.add(
        medicationId = medication.id,
        times = listOf(ScheduleTime(time = time, amount = Amount.parse(amount))),
        dayPattern = DayPattern.Daily,
        startDate = startDate,
        endDate = null,
      )
    }

    suspend fun fireAlarmAt(isoInstant: String) {
      val scheduled = assertNotNull(alarmGateway.scheduledAlarm)
      clock.current = Instant.parse(isoInstant)
      coordinator.onAlarmFired(Instant.fromEpochMilliseconds(scheduled.triggerAtMillis))
    }
  }
}
