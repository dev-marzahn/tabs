package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class LowStocksTest {
  @Test
  fun aWeeksTabletsAreNotLowBeforeOrAfterTodaysDoseAndAreTheNextDay() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("7"))
    assertLow()

    clock.current += 1.hours
    takeMondaysDose(examplin)
    assertLow()

    clock.current += 1.days
    assertLow(Low(daysLeft = 6, left("6")))
  }

  @Test
  fun yesterdaysDoseCountsForAsLongAsItIsStillDue() = withLogicFixture(mondaySeven) {
    val evening = LocalTime(20, 0)
    val examplin = addScheduled(times = listOf(eightOClock, evening))
    clock.current = Instant.parse("2026-05-05T00:30:00Z")
    stocks.setCount(examplin.medicationId, quantity("0.5"))
    assertLow(Low(daysLeft = 0, left("0.5")))
    stocks.setCount(examplin.medicationId, quantity("14"))
    assertLow(Low(daysLeft = 6, left("14")))

    val lastNight = DoseRef(examplin.scheduleId, LocalDateTime(monday, evening))
    intakes.record(Intake.Skipped(0, examplin.medicationId, lastNight, clock.current))
    assertLow()
  }

  @Test
  fun aDoseDueBeforeAScheduleChangeCountsAtItsOwnAmount() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    clock.current += 2.hours
    stocks.setCount(examplin.medicationId, quantity("4"))
    halveTheDose(examplin)
    assertLow()

    stocks.setLowStockSettings(examplin.medicationId, LowStockSettings(warningPeriodDays = 8))
    assertLow(Low(daysLeft = 7, left("4")))
  }

  @Test
  fun anAsNeededMedicationIsLowOnlyUnderItsCountOrWithNothingLeft() = withLogicFixture(mondaySeven) {
    val samplex = medications.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
    stocks.setCount(samplex.id, quantity("0.5"))
    assertLow()

    warnUnder("0.5", samplex.id)
    assertLow()
    warnUnder("0.75", samplex.id)
    assertLow(Low(daysLeft = null, left("0.5")))

    stocks.setLowStockSettings(samplex.id, LowStockSettings())
    stocks.setCount(samplex.id, StockQuantity.ZERO)
    assertLow(Low(daysLeft = null, StockLevel.NoneLeft))
  }

  @Test
  fun aCountWarnsHoweverLongStockLasts() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("400"))
    warnUnder("401", examplin.medicationId)
    assertLow(Low(daysLeft = 400, left("400")))

    stocks.setCount(examplin.medicationId, quantity("999999999999998"))
    warnUnder("999999999999999", examplin.medicationId)
    assertLow(Low(daysLeft = null, left("999999999999998")))
  }

  @Test
  fun aScheduleAboutToEndNeedsStockOnlyForItsLastDoses() = withLogicFixture(mondaySeven) {
    val examplin = addScheduled(endDate = LocalDate(2026, 5, 6))
    stocks.setCount(examplin.medicationId, quantity("3"))
    assertLow()
    warnUnder("4", examplin.medicationId)
    assertLow(Low(daysLeft = null, left("3")))
    stocks.setCount(examplin.medicationId, quantity("2"))
    assertLow(Low(daysLeft = 2, left("2")))

    stocks.setCount(examplin.medicationId, StockQuantity.ZERO)
    clock.current = Instant.parse("2026-05-06T23:59:00Z")
    assertLow(Low(daysLeft = null, StockLevel.NoneLeft))
    clock.current = Instant.parse("2026-05-07T00:00:00Z")
    assertLow()
  }

  @Test
  fun daysWithoutADoseCountAsDaysStockLasts() = withLogicFixture(mondaySeven) {
    val yetToStart = addScheduled(startDate = LocalDate(2026, 5, 8))
    stocks.setCount(yetToStart.medicationId, quantity("2"))
    assertLow(Low(daysLeft = 6, left("2")))
    stocks.setCount(yetToStart.medicationId, quantity("3"))
    assertLow()

    val everyThirdDay = addScheduled(dayPattern = DayPattern.EveryNDays(3))
    stocks.setCount(everyThirdDay.medicationId, quantity("2"))
    assertLow(Low(daysLeft = 6, left("2")))
    stocks.setCount(everyThirdDay.medicationId, quantity("3"))
    assertLow()
  }

  @Test
  fun nothingLeftIsLowHoweverFarOffTheNextDoseIs() = withLogicFixture(mondaySeven) {
    val nextMonth = addScheduled(startDate = LocalDate(2026, 6, 4))
    stocks.setCount(nextMonth.medicationId, StockQuantity.ZERO)

    assertLow(Low(daysLeft = null, StockLevel.NoneLeft))
  }

  private suspend fun LogicFixture.assertLow(vararg expected: Low) =
    assertEquals(expected.toList(), observeLow().first())
}
