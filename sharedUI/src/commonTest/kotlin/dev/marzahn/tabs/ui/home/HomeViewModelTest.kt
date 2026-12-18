package dev.marzahn.tabs.ui.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissionState
import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

  private val utc = TimeZone.UTC
  private val london = TimeZone.of("Europe/London")
  private val today = LocalDate(2026, 12, 15)
  private val yesterday = LocalDate(2026, 12, 14)
  private val defaultNow = LocalDateTime(2026, 12, 15, 13, 5).toInstant(utc)
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun emptyStateWhenNoMedicationsExist() = withHarness {
    val viewModel = createViewModel()
    val content = awaitContent(viewModel)

    assertEquals(today, content.today)
    assertEquals(HomeBody.Empty, content.body)
    assertNull(content.doseSheet)
  }

  @Test
  fun errorStateWhenMedicationReadFails() = withHarness {
    medicationDao.failObserve = true
    val viewModel = createViewModel()
    testScope.runCurrent()

    assertEquals(HomeUiState.Error, viewModel.uiState.value)
  }

  @Test
  fun groupsYesterdayActiveReminderTodayStatesAndNextMedications() = withHarness {
    val yesterdayDueAt = LocalDateTime(yesterday, LocalTime(21, 0))
    seedFullDay(yesterdayDueAt)

    val viewModel = createViewModel(
      activeReminders = ActiveReminders { setOf(yesterdayDueAt) },
    )
    val content = awaitContent(viewModel)
    val scheduleBody = assertIs<HomeBody.Schedule>(content.body)
    assertFalse(scheduleBody.showNoDosesToday)

    assertEquals(4, scheduleBody.groups.size)
    assertTrue(scheduleBody.groups[0].isYesterday)
    assertTrue(scheduleBody.groups[0].hasDueDose)
    assertEquals(LocalTime(21, 0), scheduleBody.groups[0].dueAt.time)

    val morningGroup = scheduleBody.groups[1]
    assertFalse(morningGroup.hasDueDose)
    assertEquals(DoseDisplayState.Taken(LocalDateTime(2026, 12, 15, 8, 3)), morningGroup.doses[0].state)
    assertEquals(DoseDisplayState.Skipped, morningGroup.doses[1].state)

    val noonGroup = scheduleBody.groups[2]
    assertTrue(noonGroup.hasDueDose)
    assertEquals(DoseDisplayState.Due, noonGroup.doses[0].state)

    val eveningGroup = scheduleBody.groups[3]
    assertFalse(eveningGroup.hasDueDose)
    assertEquals(DoseDisplayState.Coming, eveningGroup.doses[0].state)

    assertEquals(3, scheduleBody.nextMedications.size)
    assertEquals("Sampline", scheduleBody.nextMedications[0].medication.name)
    assertEquals(LocalDateTime(2026, 12, 16, 8, 0), scheduleBody.nextMedications[0].dueAt)
    assertEquals("Testorin", scheduleBody.nextMedications[1].medication.name)
    assertEquals(LocalDateTime(2026, 12, 17, 8, 0), scheduleBody.nextMedications[1].dueAt)
    assertEquals("Placebrin", scheduleBody.nextMedications[2].medication.name)
    assertEquals(LocalDateTime(2026, 12, 21, 21, 0), scheduleBody.nextMedications[2].dueAt)
  }

  @Test
  fun showsNoDosesTodayAboveNextWhenMedicationsExistButNoneDueToday() = withHarness {
    val testorin = medications.add(
      Medication(name = "Testorin", strength = "20 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    clock.now = LocalDateTime(2026, 12, 14, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = testorin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.EveryNDays(3),
      startDate = LocalDate(2026, 12, 14),
    )
    clock.now = defaultNow

    val viewModel = createViewModel()
    val content = awaitContent(viewModel)
    val scheduleBody = assertIs<HomeBody.Schedule>(content.body)
    assertTrue(scheduleBody.showNoDosesToday)
    assertTrue(scheduleBody.groups.isEmpty())
    assertEquals(1, scheduleBody.nextMedications.size)
    assertEquals(LocalDate(2026, 12, 17), scheduleBody.nextMedications[0].dueAt.date)
  }

  @Test
  fun minuteTickTransitionsComingDoseToDueAndRollsOverAfterMidnight() = withHarness(
    initialNow = LocalDateTime(2026, 12, 15, 7, 59).toInstant(utc),
  ) {
    val med = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )
    clock.now = LocalDateTime(2026, 12, 15, 7, 59).toInstant(utc)

    val viewModel = createViewModel()
    val before = awaitContent(viewModel)
    val beforeGroup = (before.body as HomeBody.Schedule).groups.single()
    assertEquals(DoseDisplayState.Coming, beforeGroup.doses.single().state)
    assertFalse(beforeGroup.hasDueDose)

    clock.now = LocalDateTime(2026, 12, 15, 8, 0).toInstant(utc)
    testScope.advanceTimeBy(1.minutes)
    testScope.runCurrent()

    val atEight = awaitContent(viewModel)
    val atEightGroup = (atEight.body as HomeBody.Schedule).groups.single()
    assertEquals(DoseDisplayState.Due, atEightGroup.doses.single().state)
    assertTrue(atEightGroup.hasDueDose)

    clock.now = LocalDateTime(2026, 12, 16, 0, 0).toInstant(utc)
    testScope.advanceTimeBy(1.minutes)
    testScope.runCurrent()

    val afterMidnight = awaitContent(viewModel)
    assertEquals(LocalDate(2026, 12, 16), afterMidnight.today)
    val nextDayGroup = (afterMidnight.body as HomeBody.Schedule).groups.single()
    assertEquals(LocalDate(2026, 12, 16), nextDayGroup.dueAt.date)
    assertEquals(DoseDisplayState.Coming, nextDayGroup.doses.single().state)
  }

  @Test
  fun nextMedicationResolvesDstSpringForwardGapUsingCanonicalDosesLogic() = withHarness(
    initialNow = Instant.parse("2026-03-28T10:00:00Z"),
    timeZone = london,
  ) {
    val med = medications.add(
      Medication(name = "Nightly", strength = "5 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = Instant.parse("2026-03-28T00:00:00Z")
    schedules.add(
      medicationId = med.id,
      times = listOf(ScheduleTime(LocalTime(1, 30), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 28),
    )
    val todayDose = doses.forDate(LocalDate(2026, 3, 28), london).single().dose
    clock.now = Instant.parse("2026-03-28T10:00:00Z")
    intakes.record(
      Intake.Taken(
        medicationId = med.id,
        dose = todayDose.ref,
        takenAt = Instant.parse("2026-03-28T01:30:00Z"),
        amount = todayDose.amount,
        recordedAt = clock.now,
      ),
    )

    val viewModel = createViewModel()
    val content = awaitContent(viewModel)
    val next = (content.body as HomeBody.Schedule).nextMedications.single()
    assertEquals(LocalDateTime(2026, 3, 29, 2, 0), next.dueAt)
  }

  @Test
  fun doseSheetFollowsMinuteTickAndRejectsFutureTime() = withHarness {
    val demoxil = medications.add(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = demoxil.id,
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = today,
    )
    clock.now = defaultNow

    val viewModel = createViewModel()
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()

    viewModel.doseSheet.open(item)
    val opened = awaitContent(viewModel).doseSheet!!
    assertEquals(LocalTime(13, 5), opened.selectedTakenAt)
    assertTrue(opened.isNow)
    assertFalse(opened.isLaterThanNow)

    clock.now = LocalDateTime(2026, 12, 15, 13, 6).toInstant(utc)
    testScope.advanceTimeBy(1.minutes)
    testScope.runCurrent()

    val ticked = awaitContent(viewModel).doseSheet!!
    assertEquals(LocalTime(13, 6), ticked.selectedTakenAt)
    assertTrue(ticked.isNow)

    viewModel.doseSheet.selectTakenTime(LocalTime(13, 10))
    val invalid = awaitContent(viewModel).doseSheet!!
    assertTrue(invalid.isLaterThanNow)
    assertFalse(invalid.isNow)

    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    assertTrue(intakes.getForScheduledRange(today).isEmpty())

    viewModel.doseSheet.selectTakenTime(LocalTime(12, 45))
    val valid = awaitContent(viewModel).doseSheet!!
    assertFalse(valid.isLaterThanNow)
    assertFalse(valid.isNow)

    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    val afterTake = awaitContent(viewModel)
    assertNull(afterTake.doseSheet)
    val recorded = assertIs<Intake.Taken>(intakes.getForScheduledRange(today).single())
    assertEquals(LocalDateTime(today, LocalTime(12, 45)).toInstant(utc), recorded.takenAt)
  }

  @Test
  fun yesterdayDoseDefaultsToDueTimeOnYesterdayChipAndPreservesUserPickedTime() = withHarness(
    initialNow = LocalDateTime(2026, 12, 15, 0, 30).toInstant(utc),
  ) {
    val placebrin = medications.add(
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = LocalDateTime(2026, 12, 14, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = placebrin.id,
      times = listOf(ScheduleTime(LocalTime(23, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = yesterday,
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 30).toInstant(utc)
    val yesterdayDueAt = LocalDateTime(yesterday, LocalTime(23, 0))

    val viewModel = createViewModel(
      activeReminders = ActiveReminders { setOf(yesterdayDueAt) },
    )
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()

    viewModel.doseSheet.open(item)
    val opened = awaitContent(viewModel).doseSheet!!
    assertTrue(opened.canPickYesterday)
    assertEquals(today, opened.selectedDate)
    assertEquals(LocalTime(0, 30), opened.selectedTakenAt)

    viewModel.doseSheet.selectTakenDate(yesterday)
    val yesterdayDefault = awaitContent(viewModel).doseSheet!!
    assertEquals(yesterday, yesterdayDefault.selectedDate)
    assertEquals(LocalTime(23, 0), yesterdayDefault.selectedTakenAt)
    assertFalse(yesterdayDefault.isNow)
    assertFalse(yesterdayDefault.isLaterThanNow)

    viewModel.doseSheet.selectTakenDate(today)
    val backToToday = awaitContent(viewModel).doseSheet!!
    assertEquals(today, backToToday.selectedDate)
    assertEquals(LocalTime(0, 30), backToToday.selectedTakenAt)
    assertTrue(backToToday.isNow)

    viewModel.doseSheet.selectTakenTime(LocalTime(0, 15))
    viewModel.doseSheet.selectTakenDate(yesterday)
    val keptPickedTime = awaitContent(viewModel).doseSheet!!
    assertEquals(yesterday, keptPickedTime.selectedDate)
    assertEquals(LocalTime(0, 15), keptPickedTime.selectedTakenAt)

    viewModel.doseSheet.selectTakenTime(LocalTime(23, 30))
    val picked = awaitContent(viewModel).doseSheet!!
    assertEquals(yesterday, picked.selectedDate)
    assertEquals(LocalTime(23, 30), picked.selectedTakenAt)
    assertFalse(picked.isLaterThanNow)

    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    val recorded = assertIs<Intake.Taken>(intakes.getForScheduledRange(yesterday).single())
    assertEquals(LocalDateTime(yesterday, LocalTime(23, 30)).toInstant(utc), recorded.takenAt)
  }

  @Test
  fun yesterdayDoseConfirmedWithoutPickingTimeRecordsAtYesterdayDueTime() = withHarness(
    initialNow = LocalDateTime(2026, 12, 15, 0, 30).toInstant(utc),
  ) {
    val placebrin = medications.add(
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = LocalDateTime(2026, 12, 14, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = placebrin.id,
      times = listOf(ScheduleTime(LocalTime(23, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = yesterday,
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 30).toInstant(utc)
    val yesterdayDueAt = LocalDateTime(yesterday, LocalTime(23, 0))

    val viewModel = createViewModel(
      activeReminders = ActiveReminders { setOf(yesterdayDueAt) },
    )
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()

    viewModel.doseSheet.open(item)
    viewModel.doseSheet.selectTakenDate(yesterday)
    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()

    val recorded = assertIs<Intake.Taken>(intakes.getForScheduledRange(yesterday).single())
    assertEquals(LocalDateTime(yesterday, LocalTime(23, 0)).toInstant(utc), recorded.takenAt)
  }

  @Test
  fun midnightDoseDueAt2350ResolvesAcrossMidnightWhenHomeIsAt0005() = withHarness(
    initialNow = LocalDateTime(2026, 12, 15, 0, 5).toInstant(utc),
  ) {
    val placebrin = medications.add(
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.now = LocalDateTime(2026, 12, 14, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = placebrin.id,
      times = listOf(ScheduleTime(LocalTime(23, 50), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = yesterday,
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 5).toInstant(utc)
    val yesterdayDueAt = LocalDateTime(yesterday, LocalTime(23, 50))

    val viewModel = createViewModel(
      activeReminders = ActiveReminders { setOf(yesterdayDueAt) },
    )
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()

    viewModel.doseSheet.open(item)
    val opened = awaitContent(viewModel).doseSheet!!
    assertTrue(opened.canPickYesterday)
    assertEquals(today, opened.selectedDate)
    assertEquals(LocalTime(0, 5), opened.selectedTakenAt)
    assertTrue(opened.isNow)
    assertFalse(opened.isLaterThanNow)

    viewModel.doseSheet.selectTakenTime(LocalTime(23, 55))
    val futureOnToday = awaitContent(viewModel).doseSheet!!
    assertEquals(today, futureOnToday.selectedDate)
    assertTrue(futureOnToday.isLaterThanNow)

    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    assertTrue(intakes.getForScheduledRange(yesterday).isEmpty())

    viewModel.doseSheet.selectTakenDate(yesterday)
    val validYesterday = awaitContent(viewModel).doseSheet!!
    assertEquals(yesterday, validYesterday.selectedDate)
    assertEquals(LocalTime(23, 55), validYesterday.selectedTakenAt)
    assertFalse(validYesterday.isLaterThanNow)

    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    val recorded = assertIs<Intake.Taken>(intakes.getForScheduledRange(yesterday).single())
    assertEquals(LocalDateTime(yesterday, LocalTime(23, 55)).toInstant(utc), recorded.takenAt)
  }

  @Test
  fun doseSheetSupportsSkipAndClearAnswer() = withHarness {
    val demoxil = medications.add(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = demoxil.id,
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = today,
    )
    clock.now = defaultNow

    val viewModel = createViewModel()
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()

    viewModel.doseSheet.open(item)
    viewModel.doseSheet.confirmSkip()
    testScope.runCurrent()
    val afterSkip = awaitContent(viewModel)
    val skippedItem = (afterSkip.body as HomeBody.Schedule).groups.first().doses.first()
    assertEquals(DoseDisplayState.Skipped, skippedItem.state)

    viewModel.doseSheet.open(skippedItem)
    viewModel.doseSheet.clearAnswer()
    testScope.runCurrent()
    val afterClear = awaitContent(viewModel)
    assertEquals(DoseDisplayState.Due, (afterClear.body as HomeBody.Schedule).groups.first().doses.first().state)
  }

  @Test
  fun permissionNoticesMapFromReminderPermissionsAndHandleTurnOnAndAllow() = withHarness {
    val permissions = FakeReminderPermissions(
      ReminderPermissionState(
        notificationsRequired = true,
        notificationsGranted = false,
        exactAlarmsRequired = true,
        exactAlarmsGranted = false,
      ),
    )
    val viewModel = createViewModel(permissions = permissions)

    val initial = awaitContent(viewModel)
    assertTrue(initial.notices.notificationsOff)
    assertTrue(initial.notices.exactAlarmsOff)

    viewModel.onAllowExactAlarms()
    assertEquals(1, permissions.openExactAlarmSettingsCalls)

    permissions.nextNotificationResult = false
    viewModel.onTurnOnNotifications()
    assertEquals(1, permissions.requestNotificationsCalls)
    assertEquals(1, permissions.openNotificationSettingsCalls)
    assertNull(permissions.notificationListener)

    permissions.nextNotificationResult = true
    viewModel.onTurnOnNotifications()
    assertEquals(2, permissions.requestNotificationsCalls)
    assertEquals(1, permissions.openNotificationSettingsCalls)
    assertNull(permissions.notificationListener)

    val afterGrant = awaitContent(viewModel)
    assertFalse(afterGrant.notices.notificationsOff)
    assertTrue(afterGrant.notices.exactAlarmsOff)

    permissions.state = permissions.state.copy(
      notificationsRequired = false,
      notificationsGranted = false,
      exactAlarmsGranted = true,
    )
    viewModel.onForeground()
    val preTiramisu = awaitContent(viewModel)
    assertTrue(preTiramisu.notices.notificationsOff)
    assertFalse(preTiramisu.notices.exactAlarmsOff)

    viewModel.onTurnOnNotifications()
    assertEquals(2, permissions.openNotificationSettingsCalls)
  }

  @Test
  fun repeatedWriteFailuresEmitDistinctErrorIdsAndCatchNonRuntimeExceptions() = withHarness {
    val demoxil = medications.add(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    clock.now = LocalDateTime(2026, 12, 15, 0, 0).toInstant(utc)
    schedules.add(
      medicationId = demoxil.id,
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = today,
    )
    clock.now = defaultNow

    val viewModel = createViewModel()
    val item = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.first()
    intakeDao.writeFailure = Exception("disk full")

    viewModel.doseSheet.open(item)
    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()
    val firstErrorId = assertNotNull(awaitContent(viewModel).writeErrorId)

    viewModel.doseSheet.open(item)
    viewModel.doseSheet.confirmSkip()
    testScope.runCurrent()
    val secondErrorId = assertNotNull(awaitContent(viewModel).writeErrorId)
    assertNotEquals(firstErrorId, secondErrorId)

    viewModel.doseSheet.dismissWriteError(firstErrorId)
    testScope.runCurrent()
    assertEquals(secondErrorId, awaitContent(viewModel).writeErrorId)

    viewModel.doseSheet.dismissWriteError(secondErrorId)
    testScope.runCurrent()
    assertNull(awaitContent(viewModel).writeErrorId)
  }

  private fun withHarness(
    initialNow: Instant = defaultNow,
    timeZone: TimeZone = utc,
    block: suspend TestHarness.() -> Unit,
  ) = runTest(testDispatcher) {
    val medicationDao = InMemoryMedicationDao()
    val scheduleDao = InMemoryScheduleDao()
    val intakeDao = InMemoryIntakeDao()
    val tx = InMemoryTransactionRunner(medicationDao, scheduleDao)
    val clock = FakeClock(initialNow)
    val timeZoneProvider = TimeZoneProvider { timeZone }
    val scheduler = FakeReminderScheduler()
    val versioning = ScheduleVersioning(scheduleDao)
    val schedules = ScheduleRepository(scheduleDao, versioning, medicationDao, tx, scheduler, clock, timeZoneProvider)
    val medications = MedicationRepository(medicationDao, versioning, intakeDao, tx, scheduler, clock)
    val intakes = IntakeRepository(intakeDao, scheduleDao, scheduler, clock, timeZoneProvider)
    val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
    val viewModelStore = ViewModelStore()
    try {
      TestHarness(
        testScope = this,
        viewModelStore = viewModelStore,
        medicationDao = medicationDao,
        intakeDao = intakeDao,
        clock = clock,
        timeZone = timeZone,
        medications = medications,
        schedules = schedules,
        intakes = intakes,
        doses = doses,
      ).block()
    } finally {
      viewModelStore.clear()
    }
  }

  private suspend fun TestHarness.seedFullDay(yesterdayDueAt: LocalDateTime) {
    clock.now = LocalDateTime(2026, 12, 1, 0, 0).toInstant(utc)
    val examplin = addScheduledMed(
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("1")),
        ScheduleTime(LocalTime(21, 0), Amount.parse("1")),
      ),
      pattern = DayPattern.Daily,
    )
    val sampline = addScheduledMed(
      name = "Sampline",
      strength = "5 mg/5 ml",
      form = MedicationForm.Liquid,
      unit = "ml",
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("2.5"))),
      pattern = DayPattern.Daily,
    )
    addScheduledMed(
      name = "Demoxil",
      strength = "250 mg",
      form = MedicationForm.Capsule,
      unit = "capsule",
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      pattern = DayPattern.Daily,
    )
    addScheduledMed(
      name = "Placebrin",
      strength = "1 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
      times = listOf(ScheduleTime(yesterdayDueAt.time, Amount.parse("0.5"))),
      pattern = DayPattern.Weekdays(setOf(DayOfWeek.MONDAY)),
    )
    addScheduledMed(
      name = "Testorin",
      strength = "20 mg",
      form = MedicationForm.Capsule,
      unit = "capsule",
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      pattern = DayPattern.Weekdays(setOf(DayOfWeek.THURSDAY)),
    )
    clock.now = defaultNow
    recordMorningIntakes(examplin.id, sampline.id)
  }

  private suspend fun TestHarness.addScheduledMed(
    name: String,
    strength: String,
    form: MedicationForm,
    unit: String,
    times: List<ScheduleTime>,
    pattern: DayPattern,
  ): Medication {
    val med = medications.add(Medication(name = name, strength = strength, form = form, unit = unit))
    schedules.add(
      medicationId = med.id,
      times = times,
      dayPattern = pattern,
      startDate = LocalDate(2026, 12, 1),
    )
    return med
  }

  private suspend fun TestHarness.recordMorningIntakes(examplinId: Long, samplineId: Long) {
    val todayDoses = doses.forDate(today, utc)
    val examplinMorning = todayDoses.first {
      it.dose.medication.id == examplinId && it.dose.scheduledAt.time == LocalTime(8, 0)
    }
    val samplineMorning = todayDoses.first { it.dose.medication.id == samplineId }
    intakes.record(
      Intake.Taken(
        medicationId = examplinId,
        dose = examplinMorning.dose.ref,
        takenAt = LocalDateTime(today, LocalTime(8, 3)).toInstant(utc),
        amount = Amount.parse("1"),
        recordedAt = LocalDateTime(today, LocalTime(8, 3)).toInstant(utc),
      ),
    )
    intakes.record(
      Intake.Skipped(
        medicationId = samplineId,
        dose = samplineMorning.dose.ref,
        skippedAt = LocalDateTime(today, LocalTime(8, 10)).toInstant(utc),
      ),
    )
  }

  @Test
  fun retryReminderSchedulingReturnsTrueOnSuccessAndFalseOnFailure() = withHarness {
    var shouldFail = true
    var rescheduleCalls = 0
    val scheduler = object : ReminderScheduler {
      override val exactAlarmsAllowed: Boolean = true
      override suspend fun reschedule() {
        rescheduleCalls += 1
        if (shouldFail) error("alarm service unavailable")
      }
    }
    val viewModel = createViewModel(reminderScheduler = scheduler)

    assertFalse(viewModel.retryReminderScheduling())
    assertEquals(1, rescheduleCalls)

    shouldFail = false
    assertTrue(viewModel.retryReminderScheduling())
    assertEquals(2, rescheduleCalls)
  }

  private class TestHarness(
    val testScope: TestScope,
    val viewModelStore: ViewModelStore,
    val medicationDao: InMemoryMedicationDao,
    val intakeDao: InMemoryIntakeDao,
    val clock: FakeClock,
    val timeZone: TimeZone,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val doses: Doses,
  ) {
    fun createViewModel(
      permissions: ReminderPermissions = FakeReminderPermissions(grantedState()),
      activeReminders: ActiveReminders = ActiveReminders { emptySet() },
      reminderScheduler: ReminderScheduler = FakeReminderScheduler(),
    ): HomeViewModel {
      val factory = viewModelFactory {
        initializer {
          HomeViewModel(
            scheduleLoader = HomeScheduleLoader(
              medicationRepository = medications,
              scheduleRepository = schedules,
              intakeRepository = intakes,
              doses = doses,
              activeReminders = activeReminders,
            ),
            intakeRepository = intakes,
            clock = clock,
            timeZoneProvider = TimeZoneProvider { timeZone },
            reminderPermissions = permissions,
            reminderScheduler = reminderScheduler,
          )
        }
      }
      return ViewModelProvider.create(viewModelStore, factory)[HomeViewModel::class]
    }

    fun awaitContent(viewModel: HomeViewModel): HomeUiState.Content {
      testScope.runCurrent()
      return assertIs<HomeUiState.Content>(viewModel.uiState.value)
    }

    private fun grantedState() = ReminderPermissionState(
      notificationsRequired = false,
      notificationsGranted = true,
      exactAlarmsRequired = false,
      exactAlarmsGranted = true,
    )
  }

  private class FakeReminderPermissions(
    var state: ReminderPermissionState,
    var nextNotificationResult: Boolean = false,
  ) : ReminderPermissions {
    var requestNotificationsCalls: Int = 0
    var openNotificationSettingsCalls: Int = 0
    var openExactAlarmSettingsCalls: Int = 0
    var notificationListener: ((Boolean) -> Unit)? = null

    override fun currentState(): ReminderPermissionState = state

    override fun requestNotifications() {
      requestNotificationsCalls++
      if (nextNotificationResult) {
        state = state.copy(notificationsGranted = true)
      }
      notificationListener?.invoke(nextNotificationResult)
    }

    override fun setNotificationResultListener(listener: ((Boolean) -> Unit)?) {
      notificationListener = listener
    }

    override fun openNotificationSettings() {
      openNotificationSettingsCalls++
    }

    override fun openExactAlarmSettings() {
      openExactAlarmSettingsCalls++
    }
  }
}
