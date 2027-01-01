package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.StockLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class StockViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val harness = StockTestHarness()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun showsTheCountAndWhenItWasMade() = runTest(testDispatcher) {
    val viewModel = open(harness.addExamplinWithStock().id)

    val content = viewModel.content()
    assertEquals(StockLevel.Left(quantity("10")), content.stock.level)
    assertEquals(LocalDateTime(2026, 12, 14, 9, 0), content.countedAt)
  }

  @Test
  fun followsTakenAmountsWhileOpen() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("1").id
    val viewModel = open(medicationId)

    harness.stockDao.recordTaken(medicationId, "1")
    advanceUntilIdle()
    assertEquals(StockLevel.NoneLeft, viewModel.content().stock.level)

    harness.stockDao.recordTaken(medicationId, "1")
    advanceUntilIdle()
    assertEquals(StockLevel.TakenBeyondCount(quantity("1")), viewModel.content().stock.level)
  }

  @Test
  fun whatIsLeftAndItsWarningAlwaysChangeTogether() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("6").id
    val viewModel = open(medicationId)
    val shown = mutableListOf<Pair<StockLevel, Int?>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect { state ->
        val content = assertIs<StockUiState.Content>(state)
        shown += content.stock.level to content.lowReason?.daysLeft
      }
    }

    harness.stocks.addRefill(medicationId, Amount.parse("28"))
    advanceUntilIdle()
    harness.stocks.setLowStockSettings(medicationId, LowStockSettings(warningPeriodDays = 90))
    advanceUntilIdle()

    val thirtyFourLeft = StockLevel.Left(quantity("34"))
    assertEquals(
      listOf<Pair<StockLevel, Int?>>(
        StockLevel.Left(quantity("6")) to 6,
        thirtyFourLeft to null,
        thirtyFourLeft to 34,
      ),
      shown,
    )
  }

  @Test
  fun stoppingAsksFirstThenDeletesTheCountAndSaysSo() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.confirm()
    advanceUntilIdle()
    assertNotNull(harness.stocks.observe(medicationId).first())

    viewModel.askToStop()
    assertEquals(StockStep.ConfirmingStop, viewModel.content().step)
    viewModel.cancel()
    assertEquals(StockStep.Idle, viewModel.content().step)

    viewModel.askToStop()
    viewModel.confirm()
    advanceUntilIdle()

    assertNull(harness.stocks.observe(medicationId).first())
    assertEquals(listOf(StockEffect.StockGone), effects)
    assertEquals(StockNotice.Stopped(medicationId, "Examplin"), harness.notices.posted.value?.notice)
  }

  @Test
  fun aFailedStopKeepsTheCountAndCanBeTriedAgain() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.askToStop()
    viewModel.confirm()
    advanceUntilIdle()

    assertEquals(listOf(StockEffect.StopFailed), effects)
    assertEquals(StockStep.Idle, viewModel.content().step)
    assertNotNull(harness.stocks.observe(medicationId).first())
    assertNull(harness.notices.posted.value)
  }

  @Test
  fun aDoseTakenDuringAFailedStopLowersTheCount() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("10").id
    val viewModel = open(medicationId)
    harness.stockDao.writeFailure = IllegalStateException("disk full")
    harness.stockDao.deleteDuration = 1.seconds

    viewModel.askToStop()
    viewModel.confirm()
    runCurrent()
    harness.stockDao.recordTaken(medicationId, "1")
    runCurrent()
    assertEquals(StockStep.Changing, viewModel.content().step)
    advanceUntilIdle()

    assertEquals(StockStep.Idle, viewModel.content().step)
    assertEquals(StockLevel.Left(quantity("9")), viewModel.content().stock.level)
  }

  @Test
  fun aWrongRefillIsRemovedOnceConfirmedAndTheScreenStays() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    listOf("28", "56").forEach { harness.stocks.addRefill(medicationId, Amount.parse(it)) }
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    val wrong = viewModel.refillOf("56")

    viewModel.askToRemove(wrong)
    viewModel.cancel()
    viewModel.confirm()
    advanceUntilIdle()
    assertEquals(StockLevel.Left(quantity("89")), viewModel.content().stock.level)

    viewModel.askToRemove(wrong)
    repeat(2) { viewModel.confirm() }
    advanceUntilIdle()

    assertEquals(listOf(Amount.parse("28")), viewModel.content().refillsNewestFirst.map { it.refill.quantity })
    assertEquals(StockLevel.Left(quantity("33")), viewModel.content().stock.level)
    assertEquals(StockStep.Idle, viewModel.content().step)
    assertEquals(emptyList(), effects)
    assertEquals(
      StockNotice.Changed(medicationId, StockChange.RefillRemoved, StockLevel.Left(quantity("33")), "tablet"),
      harness.notices.posted.value?.notice,
    )

    harness.stockDao.recordTaken(medicationId, "1")
    advanceUntilIdle()
    assertEquals(StockLevel.Left(quantity("32")), viewModel.content().stock.level)
  }

  @Test
  fun stockStaysLockedDuringASlowRemovalUntilTheRefillIsGone() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    harness.stocks.addRefill(medicationId, Amount.parse("28"))
    val viewModel = open(medicationId)
    harness.stockDao.deleteDuration = 1.seconds
    viewModel.askToRemove(viewModel.refillOf("28"))
    viewModel.confirm()
    val shown = mutableListOf<Pair<StockStep, Int>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect { state ->
        val content = assertIs<StockUiState.Content>(state)
        shown += content.step to content.refillsNewestFirst.size
      }
    }
    advanceUntilIdle()

    assertEquals(listOf(StockStep.Changing to 1, StockStep.Idle to 0), shown)
  }

  @Test
  fun aFailedRemovalKeepsTheRefillAndNeverSaysItWasRemoved()= runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    harness.stocks.addRefill(medicationId, Amount.parse("28"))
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.askToRemove(viewModel.refillOf("28"))
    viewModel.confirm()
    advanceUntilIdle()

    assertEquals(listOf(StockEffect.RemovalFailed), effects)
    assertEquals(StockLevel.Left(quantity("33")), viewModel.content().stock.level)
    assertEquals(StockStep.Idle, viewModel.content().step)
    assertNull(harness.notices.posted.value)
  }

  @Test
  fun aMedicationArchivedMeanwhileIsReportedGoneOnce() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    harness.medications.archive(medicationId)
    advanceUntilIdle()
    harness.stockDao.recordTaken(medicationId, "1")
    advanceUntilIdle()

    assertEquals(listOf(StockEffect.MedicationGone), effects)
    assertEquals(StockNotice.MedicationGone, harness.notices.posted.value?.notice)
  }

  @Test
  fun withoutStockThereIsNothingToShow() = runTest(testDispatcher) {
    val viewModel = open(harness.addExamplin().id)
    val effects = collectEffects(viewModel)

    assertEquals(StockUiState.Loading, viewModel.uiState.value)
    assertEquals(listOf(StockEffect.StockGone), effects)
    assertNull(harness.notices.posted.value)
  }

  @Test
  fun anUnreadableStockIsAnError() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    harness.stockDao.readFailure = IllegalStateException("unreadable")

    assertEquals(StockUiState.Error, open(medicationId).uiState.value)
  }

  private fun TestScope.open(medicationId: Long): StockViewModel =
    StockViewModel(medicationId, harness.stocks, harness.timeZoneProvider, harness.reader, harness.notices)
      .also { advanceUntilIdle() }

  private fun StockViewModel.content() = assertIs<StockUiState.Content>(uiState.value)

  private fun StockViewModel.refillOf(quantity: String) =
    content().refillsNewestFirst.single { it.refill.quantity == Amount.parse(quantity) }
}
