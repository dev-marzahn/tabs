package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class StockCountdownTest {
  private val mondayNine = Instant.parse("2026-05-04T09:00:00Z")
  private val monday = LocalDate(2026, 5, 4)
  private val tuesday = LocalDate(2026, 5, 5)

  @Test
  fun takenIntakesAfterTheCountTakeTheirExactAmountOffHoweverTheyAreRecorded() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    intakes.record(taken(examplin, monday, at = mondayNine - 1.hours))
    stocks.setCount(examplin.medicationId, quantity("10"))

    clock.current = Instant.parse("2026-05-06T12:00:00Z")
    intakes.record(taken(examplin, tuesday, at = clock.current - 1.hours, amount = "0.25"))
    intakes.recordAll(listOf(taken(examplin, LocalDate(2026, 5, 6))))
    intakes.recordTakenForDose(
      dose = examplin.doseOn(LocalDate(2026, 5, 3)),
      medicationId = examplin.medicationId,
      amount = amount("1"),
      takenAt = clock.current,
      recordedAt = clock.current,
    )
    takeNow(examplin, "0.5")

    assertEquals(left("7.25"), levelOf(examplin))
  }

  @Test
  fun doseMarkedTakenLateCountsOnlyWhenTakenAfterTheCount() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    clock.current = Instant.parse("2026-05-06T12:00:00Z")

    intakes.record(taken(examplin, monday, at = mondayNine - 1.minutes))
    assertEquals(left("10"), levelOf(examplin))

    intakes.record(taken(examplin, tuesday, at = Instant.parse("2026-05-05T08:10:00Z")))
    assertEquals(left("9"), levelOf(examplin))
  }

  @Test
  fun atTheCountsOwnMinuteTheOrderOfRecordingDecides() = withLogicFixture(mondayNine + 20.seconds) {
    val examplin = addExamplin()
    val beforeCount = unscheduled.record(
      examplin.medicationId,
      UnscheduledIntakeEntry(amount("1"), mondayNine, clock.current, TimeZone.UTC),
    )
    clock.current += 10.seconds
    stocks.setCount(examplin.medicationId, quantity("10"))
    clock.current += 10.seconds

    unscheduled.update(
      beforeCount.id,
      UnscheduledIntakeEntry(amount("2"), beforeCount.takenAt, clock.current, TimeZone.UTC),
    )
    assertEquals(left("10"), levelOf(examplin))

    unscheduled.record(
      examplin.medicationId,
      UnscheduledIntakeEntry(amount("1"), mondayNine, clock.current, TimeZone.UTC),
    )
    assertEquals(left("9"), levelOf(examplin))
  }

  @Test
  fun takenNowFollowsTheOrderOfRecordingAfterTheClockWentBack() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    takeNow(examplin, "4")
    clock.current -= 2.hours
    stocks.setCount(examplin.medicationId, quantity("10"))
    assertEquals(left("10"), levelOf(examplin))

    clock.current -= 2.hours
    val extra = takeNow(examplin, "1")
    intakes.recordAll(listOf(taken(examplin, monday)))
    assertEquals(left("8"), levelOf(examplin))

    clock.current += 30.minutes
    unscheduled.update(extra.id, UnscheduledIntakeEntry(amount("3"), extra.takenAt, clock.current, TimeZone.UTC))
    assertEquals(left("6"), levelOf(examplin))

    unscheduled.record(
      examplin.medicationId,
      UnscheduledIntakeEntry(amount("1"), clock.current - 5.minutes, clock.current, TimeZone.UTC),
    )
    assertEquals(left("6"), levelOf(examplin))
  }

  @Test
  fun takenNowCountsWhenTheMinutePassesBeforeItIsSaved() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    clock.current -= 1.hours
    val tappedAt = clock.current + 59.seconds + 950.milliseconds
    val takenAll = taken(examplin, monday).copy(recordedAt = tappedAt)
    clock.current = tappedAt + 100.milliseconds

    intakes.recordAll(listOf(takenAll))
    assertEquals(left("9"), levelOf(examplin))

    intakes.record(takenAll.copy(dose = examplin.doseOn(LocalDate(2026, 5, 3))))
    unscheduled.record(
      examplin.medicationId,
      UnscheduledIntakeEntry(amount("1"), takenAll.takenAt, tappedAt, TimeZone.UTC),
    )
    assertEquals(left("7"), levelOf(examplin))
  }

  @Test
  fun changedAnswerLeavesStockAsIfItWereTheOnlyOne() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    val beforeCount = unscheduled.record(
      examplin.medicationId,
      UnscheduledIntakeEntry(amount("1"), mondayNine - 1.hours, clock.current, TimeZone.UTC),
    )
    stocks.setCount(examplin.medicationId, quantity("10"))
    clock.current += 3.hours

    unscheduled.update(
      beforeCount.id,
      UnscheduledIntakeEntry(amount("2"), clock.current - 1.hours, clock.current, TimeZone.UTC),
    )
    assertEquals(left("8"), levelOf(examplin))
    unscheduled.update(
      beforeCount.id,
      UnscheduledIntakeEntry(amount("2"), mondayNine - 1.hours, clock.current, TimeZone.UTC),
    )
    assertEquals(left("10"), levelOf(examplin))
    unscheduled.delete(beforeCount.id)
    assertEquals(left("10"), levelOf(examplin))

    intakes.record(taken(examplin, monday))
    intakes.record(taken(examplin, monday, amount = "0.5"))
    assertEquals(left("9.5"), levelOf(examplin))
    intakes.record(Intake.Skipped(0, examplin.medicationId, examplin.doseOn(monday), clock.current))
    assertEquals(left("10"), levelOf(examplin))
    intakes.record(taken(examplin, monday))
    assertEquals(left("9"), levelOf(examplin))
    intakes.clearForDose(examplin.doseOn(monday))
    assertEquals(left("10"), levelOf(examplin))
  }

  @Test
  fun batchThatFailsHalfwayLeavesIntakesAndStockAsTheyWere() = withLogicFixture(mondayNine) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    val unknownSchedule = examplin.copy(scheduleId = examplin.scheduleId + 1)

    assertFails {
      intakes.recordAll(listOf(taken(examplin, monday), taken(unknownSchedule, monday)))
    }

    assertEquals(emptyList(), intakes.getAll())
    assertEquals(left("10"), levelOf(examplin))
  }

  private suspend fun LogicFixture.levelOf(medication: ScheduledMedication): StockLevel? =
    stockOf(medication)?.level

  private fun ScheduledMedication.doseOn(date: LocalDate): DoseRef =
    DoseRef(scheduleId, LocalDateTime(date, LocalTime(8, 0)))

  private fun LogicFixture.taken(
    medication: ScheduledMedication,
    date: LocalDate,
    at: Instant = clock.current,
    amount: String = "1",
  ): Intake.Taken =
    Intake.Taken(
      medicationId = medication.medicationId,
      dose = medication.doseOn(date),
      takenAt = at,
      amount = amount(amount),
      recordedAt = clock.current,
    )
}
