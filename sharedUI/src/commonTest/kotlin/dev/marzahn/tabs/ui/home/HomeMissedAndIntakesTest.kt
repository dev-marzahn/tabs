package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.ui.common.DoseDisplayState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeMissedAndIntakesTest {

  private val utc = TimeZone.UTC
  private val today = LocalDate(2026, 12, 15)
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
  fun todaysDosePastItsWindowShowsMissedAndTakingItRecordsAfterMissed() = withHarness {
    val examplin = addDailyMed("Examplin", morningAnd(LocalTime(12, 0)))

    val viewModel = createViewModel()
    val morningGroup = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first()
    val missed = morningGroup.doses.single()
    assertEquals(DoseDisplayState.Missed, missed.state)
    assertFalse(morningGroup.hasDueDose)

    viewModel.doseSheet.open(missed)
    viewModel.doseSheet.selectTakenTime(LocalTime(8, 20))
    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()

    val taken = (awaitContent(viewModel).body as HomeBody.Schedule).groups.first().doses.single()
    assertEquals(examplin.id, taken.dose.medication.id)
    assertEquals(
      DoseDisplayState.Taken(LocalDateTime(today, LocalTime(8, 20)), recordedAfterMissed = true),
      taken.state,
    )
  }

  @Test
  fun takingAComingDoseEarlyAnswersOnlyThatDoseAndReschedulesReminders() = withHarness {
    val examplin = addDailyMed("Examplin", listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))))
    addDailyMed("Demoxil", listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))))
    val viewModel = createViewModel()
    val evening = assertIs<HomeBody.Schedule>(awaitContent(viewModel).body).groups.single()
    val early = evening.doses.first { it.dose.medication.id == examplin.id }
    assertEquals(DoseDisplayState.Coming, early.state)
    val reschedulesBefore = repositoryReminders.rescheduleCalls

    viewModel.doseSheet.open(early)
    viewModel.doseSheet.confirmTake()
    testScope.runCurrent()

    assertEquals(reschedulesBefore + 1, repositoryReminders.rescheduleCalls)
    assertEquals(listOf(early.dose.ref), intakes.getForScheduledRange(today).map { it.dose })
    val states = assertIs<HomeBody.Schedule>(awaitContent(viewModel).body).groups.single().doses
      .associate { it.dose.medication.name to it.state }
    assertIs<DoseDisplayState.Taken>(states.getValue("Examplin"))
    assertEquals(DoseDisplayState.Coming, states.getValue("Demoxil"))
  }

  @Test
  fun missedDoseKeepsTheMedicationInNextWhileADueDoseHidesIt() = withHarness {
    val examplin = addDailyMed("Examplin", morningAnd(LocalTime(12, 0)))
    addDailyMed("Demoxil", listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))))
    val noonDose = doses.forDate(today, utc)
      .first { it.dose.medication.id == examplin.id && it.dose.scheduledAt.time == LocalTime(12, 0) }
    intakes.record(
      Intake.Skipped(medicationId = examplin.id, dose = noonDose.dose.ref, skippedAt = clock.now),
    )

    val viewModel = createViewModel()
    val body = assertIs<HomeBody.Schedule>(awaitContent(viewModel).body)

    assertEquals(listOf("Examplin"), body.nextMedications.map { it.medication.name })
  }

  @Test
  fun archivedAndAsNeededMedicationsShowNoDoseAndNoNextRow() = withHarness {
    addDailyMed("Examplin", listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))))
    val archived = addDailyMed("Placebrin", listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))))
    medications.archive(archived.id)
    addAsNeededMed("Samplex")

    val viewModel = createViewModel()
    val body = assertIs<HomeBody.Schedule>(awaitContent(viewModel).body)

    val shown = body.groups.flatMap { group -> group.doses.map { it.dose.medication.name } }
    assertEquals(listOf("Examplin"), shown)
    assertTrue(body.nextMedications.none { it.medication.name in setOf("Placebrin", "Samplex") })
    assertEquals(listOf("Samplex"), body.asNeededMedications.map { it.name })
  }

  @Test
  fun everyMedicationArchivedShowsAllArchived() = withHarness {
    val examplin = addDailyMed("Examplin", listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))))
    medications.archive(examplin.id)

    val viewModel = createViewModel()

    assertEquals(HomeBody.AllArchived, awaitContent(viewModel).body)
  }

  @Test
  fun unscheduledIntakesJoinTheDoseGroupOfTheirMinuteOrFormTheirOwn() = withHarness {
    val examplin = addDailyMed("Examplin", morningAnd(LocalTime(21, 0)))
    val samplex = addAsNeededMed("Samplex")
    unscheduled.record(samplex.id, UnscheduledIntakeEntry(Amount.parse("2"), at(LocalTime(8, 0, 40)), clock.now, utc))
    unscheduled.record(examplin.id, UnscheduledIntakeEntry(Amount.parse("0.5"), at(LocalTime(11, 15)), clock.now, utc))

    val viewModel = createViewModel()
    val groups = assertIs<HomeBody.Schedule>(awaitContent(viewModel).body).groups

    assertEquals(listOf(LocalTime(8, 0), LocalTime(11, 15), LocalTime(21, 0)), groups.map { it.dueAt.time })
    val morning = groups[0]
    assertEquals(1, morning.doses.size)
    assertEquals(listOf("Samplex"), morning.unscheduledIntakes.map { it.medication.name })
    assertEquals(2, morning.rowCount)
    val intakeOnly = groups[1]
    assertTrue(intakeOnly.doses.isEmpty())
    assertFalse(intakeOnly.hasDueDose)
    assertEquals(Amount.parse("0.5"), intakeOnly.unscheduledIntakes.single().intake.amount)
    assertTrue(intakes.getForScheduledRange(today).isEmpty())
  }

  private fun at(time: LocalTime) = LocalDateTime(today, time).toInstant(utc)

  private fun withHarness(block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(testDispatcher, at(LocalTime(13, 5)), utc, block)
}
