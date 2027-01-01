package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import dev.marzahn.tabs.logic.repository.ScheduleEditData
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class StockRepositoryTest {
  private val now = Instant.parse("2026-05-04T09:00:00Z")

  @Test
  fun observedStockFollowsTheCountEachIntakeAndEachRefill() = withLogicFixture(now) {
    val examplin = addExamplin()
    coroutineScope {
      val observed = stocks.observe(examplin.medicationId).map { it?.level }.distinctUntilChanged().produceIn(this)
      assertNull(observed.receive())

      stocks.setCount(examplin.medicationId, quantity("10"))
      assertEquals(left("10"), observed.receive())
      takeNow(examplin, "1")
      assertEquals(left("9"), observed.receive())
      stocks.addRefill(examplin.medicationId, amount("28"))
      assertEquals(left("37"), observed.receive())
      observed.cancel()
    }
  }

  @Test
  fun levelsCoverEveryMedicationWithStockArchivedOnesIncluded() = withLogicFixture(now) {
    val active = addExamplin()
    val archived = addExamplin()
    addExamplin()
    stocks.setCount(active.medicationId, quantity("10"))
    stocks.setCount(archived.medicationId, StockQuantity.ZERO)
    takeNow(archived, "1")
    medications.archive(archived.medicationId)

    assertEquals(
      mapOf(
        active.medicationId to left("10"),
        archived.medicationId to StockLevel.TakenBeyondCount(quantity("1")),
      ),
      stocks.observeLevelsByMedication().first(),
    )
  }

  @Test
  fun countAndItsTimeStayAsEnteredUntilANewCountReplacesThemAndEveryChange() = withLogicFixture(now) {
    val examplin = addExamplin()
    assertNull(stockOf(examplin))

    assertEquals(StockChangeResult.Saved, stocks.setCount(examplin.medicationId, quantity("1.5")))
    clock.current += 1.hours
    assertEquals(StockChangeResult.Saved, stocks.addRefill(examplin.medicationId, amount("2")))
    takeNow(examplin, "4")

    val changed = checkNotNull(stockOf(examplin))
    assertEquals(quantity("1.5") to now, changed.count to changed.countedAt)
    assertEquals(StockLevel.TakenBeyondCount(quantity("0.5")), changed.level)

    stocks.setCount(examplin.medicationId, StockQuantity.ZERO)
    assertEquals(
      Stock(StockLevel.NoneLeft, StockQuantity.ZERO, now + 1.hours, emptyList(), LowStockSettings()),
      stockOf(examplin),
    )
  }

  @Test
  fun lowStockSettingsStayUntilStockIsStopped() = withLogicFixture(now) {
    val examplin = addExamplin()
    val settings = LowStockSettings(warningPeriodDays = 14, warningCount = amount("10.5"))
    assertEquals(
      StartedStockChangeResult.StockStopped,
      stocks.setLowStockSettings(examplin.medicationId, settings),
    )
    stocks.setCount(examplin.medicationId, quantity("10"))
    assertEquals(LowStockSettings(warningPeriodDays = 7, warningCount = null), stockOf(examplin)?.lowStockSettings)

    assertEquals(StockChangeResult.Saved, stocks.setLowStockSettings(examplin.medicationId, settings))
    stocks.addRefill(examplin.medicationId, amount("28"))
    stocks.setCount(examplin.medicationId, quantity("20"))
    medications.archive(examplin.medicationId)
    medications.restore(examplin.medicationId)
    assertEquals(settings, stockOf(examplin)?.lowStockSettings)

    stocks.stop(examplin.medicationId)
    stocks.setCount(examplin.medicationId, quantity("20"))
    assertEquals(LowStockSettings(), stockOf(examplin)?.lowStockSettings)
  }

  @Test
  fun stoppingKeepsEveryIntakeAndStartingAgainCountsAfresh() = withLogicFixture(now) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    val intake = takeNow(examplin, "1")

    assertEquals(StockChangeResult.Saved, stocks.stop(examplin.medicationId))

    assertNull(stockOf(examplin))
    assertEquals(listOf(intake), intakes.getAll())
    assertEquals(StartedStockChangeResult.StockStopped, stocks.addRefill(examplin.medicationId, amount("28")))

    stocks.setCount(examplin.medicationId, quantity("5"))
    assertEquals(left("5"), stockOf(examplin)?.level)
  }

  @Test
  fun refillIsReducedByTheExcessAndComesOffAgainWhenRemoved() = withLogicFixture(now) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, StockQuantity.ZERO)
    val lateTablet = takeNow(examplin, "1")
    assertEquals(left("27"), stockOf(examplin)?.levelAfterRefill(amount("28")))

    stocks.addRefill(examplin.medicationId, amount("28"))
    clock.current += 1.hours
    stocks.addRefill(examplin.medicationId, amount("56"))

    val refilled = checkNotNull(stockOf(examplin))
    val (second, first) = refilled.refillsNewestFirst
    assertEquals(left("83"), refilled.level)
    assertEquals(amount("28") to now, first.quantity to first.addedAt)
    assertEquals(amount("56") to now + 1.hours, second.quantity to second.addedAt)
    assertEquals(left("27"), refilled.levelWithout(second))

    assertEquals(StockChangeResult.Saved, stocks.removeRefill(examplin.medicationId, second.id))
    assertEquals(left("27"), stockOf(examplin)?.level)
    stocks.removeRefill(examplin.medicationId, first.id)
    assertEquals(StockLevel.TakenBeyondCount(quantity("1")), stockOf(examplin)?.level)
    unscheduled.delete(lateTablet.id)
    assertEquals(StockLevel.NoneLeft, stockOf(examplin)?.level)
  }

  @Test
  fun archivedStockRefusesTheUsersChangesButFollowsChangedAnswers() = withLogicFixture(now) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    stocks.addRefill(examplin.medicationId, amount("28"))
    val intake = takeNow(examplin, "1")
    val beforeArchiving = checkNotNull(stockOf(examplin))
    medications.archive(examplin.medicationId)

    assertEveryChangeFindsTheMedicationGone(examplin, beforeArchiving.refillsNewestFirst.single().id)
    assertEquals(beforeArchiving, stockOf(examplin))

    unscheduled.delete(intake.id)
    medications.restore(examplin.medicationId)

    assertEquals(beforeArchiving.copy(level = left("38")), stockOf(examplin))
  }

  @Test
  fun deletingAMedicationDeletesItsStockAndLeavesTheOthers() = withLogicFixture(now) {
    val deleted = addExamplin()
    val kept = addExamplin()
    for (medication in listOf(deleted, kept)) {
      stocks.setCount(medication.medicationId, quantity("10"))
      stocks.addRefill(medication.medicationId, amount("28"))
    }

    medications.delete(deleted.medicationId)

    assertEquals(mapOf(kept.medicationId to left("38")), stocks.observeLevelsByMedication().first())
    assertEveryChangeFindsTheMedicationGone(deleted, refillId = 1)
  }

  @Test
  fun newCountThatFailsToSaveKeepsTheOldOneAndItsRefills() = runBlocking {
    val db = createInMemoryTabsDatabase()
    try {
      with(LogicFixture(db, now)) {
        val examplin = addExamplin()
        stocks.setCount(examplin.medicationId, quantity("10"))
        stocks.addRefill(examplin.medicationId, amount("28"))
        val before = stockOf(examplin)
        val fullStorage = object : StockDao by db.stockDao() {
          override suspend fun insert(entity: StockEntity): Long = error("database or disk is full")
        }
        val failing = StockRepository(db.medicationDao(), fullStorage, RoomTransactionRunner(db), clock)

        assertFailsWith<IllegalStateException> { failing.setCount(examplin.medicationId, quantity("5")) }
        assertEquals(before, stockOf(examplin))
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun onlyAChangedUnitStopsStock() = withLogicFixture(now) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    val sameUnit = MedicationDetailsUpdate("Samplex", "5 mg", MedicationForm.Other, "tablet")

    editor.saveEdit(examplin.medicationId, sameUnit, scheduleWithAmount(examplin, "0.5"))
    assertEquals(left("10"), stockOf(examplin)?.level)

    editor.saveEdit(examplin.medicationId, sameUnit.copy(unit = "capsule"), scheduleWithAmount(examplin, "2"))
    assertNull(stockOf(examplin))
  }

  @Test
  fun levelStaysExactPastTheDigitsAnAmountCanHold() = withLogicFixture(now) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("10"))
    takeNow(examplin, "0.333333333333333")
    assertEquals(left("9.666666666666667"), stockOf(examplin)?.level)

    stocks.setCount(examplin.medicationId, quantity("999999999999999"))
    stocks.addRefill(examplin.medicationId, amount("0.000000000000001"))
    stocks.addRefill(examplin.medicationId, amount("28"))
    val level = stockOf(examplin)?.level as StockLevel.Left
    assertEquals("1000000000000027.000000000000001", level.quantity.toDecimalString())
  }
}

private suspend fun LogicFixture.assertEveryChangeFindsTheMedicationGone(
  medication: ScheduledMedication,
  refillId: Long,
) {
  val results = listOf(
    stocks.setCount(medication.medicationId, quantity("5")),
    stocks.stop(medication.medicationId),
    stocks.addRefill(medication.medicationId, amount("28")),
    stocks.removeRefill(medication.medicationId, refillId),
    stocks.setLowStockSettings(medication.medicationId, LowStockSettings(warningPeriodDays = 1)),
  )
  assertEquals(List(results.size) { StockChangeResult.MedicationGone }, results)
}

private suspend fun LogicFixture.scheduleWithAmount(examplin: ScheduledMedication, text: String): ScheduleEditData {
  val active = checkNotNull(schedules.getActiveForMedication(examplin.medicationId))
  return ScheduleEditData(
    times = listOf(ScheduleTime(LocalTime(8, 0), amount(text))),
    dayPattern = active.dayPattern,
    startDate = active.startDate,
    endDate = active.endDate,
  )
}
