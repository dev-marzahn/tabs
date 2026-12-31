package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.StockQuantity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

private val inTheEvening = listOf(ScheduleTime(LocalTime(20, 0), Amount.parse("1")))

@OptIn(ExperimentalCoroutinesApi::class)
class HomeLowStockTest {
  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun noneLeftComesFirstThenTheFewestDaysThenThoseWithoutDays() = withHarness {
    addAsNeededWithStock("Asneedin", 4).also { warnUnderTen(it) }
    addDailyWithStock("Sixdaysin", 6)
    addDailyWithStock("beta", 2)
    addDailyWithStock("Alpha", 2)
    addDailyWithStock("Zeronin", 0)
    addAsNeededWithStock("Emptin", 0)
    addDailyWithStock("Plentyin", 60)

    assertEquals(
      listOf("Emptin", "Zeronin", "Alpha", "beta", "Sixdaysin", "Asneedin"),
      lowNames(createViewModel()),
    )
  }

  @Test
  fun aRefillTakesTheMedicationOffTodayAndTheOthersStay() = withHarness {
    val examplin = addDailyWithStock("Examplin", 2)
    addDailyWithStock("Samplex", 3)
    val viewModel = createViewModel()
    assertEquals(listOf("Examplin", "Samplex"), lowNames(viewModel))

    stocks.addRefill(examplin.id, Amount.parse("28"))

    assertEquals(listOf("Samplex"), lowNames(viewModel))
  }

  private suspend fun HomeTestHarness.warnUnderTen(medication: Medication) =
    stocks.setLowStockSettings(medication.id, LowStockSettings(warningCount = Amount.parse("10")))

  private suspend fun HomeTestHarness.addDailyWithStock(name: String, count: Int): Medication =
    addDailyMed(name, inTheEvening).also { setCount(it, count) }

  private suspend fun HomeTestHarness.addAsNeededWithStock(name: String, count: Int): Medication =
    addAsNeededMed(name).also { setCount(it, count) }

  private suspend fun HomeTestHarness.setCount(medication: Medication, count: Int) =
    stocks.setCount(medication.id, if (count == 0) StockQuantity.ZERO else StockQuantity.of(Amount.parse("$count")))

  private fun HomeTestHarness.lowNames(viewModel: HomeViewModel): List<String> =
    assertIs<HomeBody.Schedule>(awaitContent(viewModel).body).lowStocks.map { it.medication.name }

  private fun withHarness(block: suspend HomeTestHarness.() -> Unit) =
    runHomeTest(testDispatcher, Instant.parse("2026-12-15T09:00:00Z"), TimeZone.UTC, block)
}
