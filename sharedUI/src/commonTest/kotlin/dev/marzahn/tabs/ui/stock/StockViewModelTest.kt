package dev.marzahn.tabs.ui.stock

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
  fun stoppingAsksFirstThenDeletesTheCountAndSaysSo() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.stopKeepingStock()
    advanceUntilIdle()
    assertNotNull(harness.stocks.observe(medicationId).first())

    viewModel.askToStop()
    assertEquals(StockStopping.Confirming, viewModel.content().stopping)
    viewModel.keepStock()
    assertEquals(StockStopping.NotAsked, viewModel.content().stopping)

    viewModel.askToStop()
    viewModel.stopKeepingStock()
    advanceUntilIdle()

    assertNull(harness.stocks.observe(medicationId).first())
    assertEquals(listOf(StockEffect.StockGone), effects)
    assertEquals(StockNotice.Stopped("Examplin"), harness.notices.posted.value?.notice)
  }

  @Test
  fun aFailedStopKeepsTheCountAndCanBeTriedAgain() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.askToStop()
    viewModel.stopKeepingStock()
    advanceUntilIdle()

    assertEquals(listOf(StockEffect.StopFailed), effects)
    assertEquals(StockStopping.NotAsked, viewModel.content().stopping)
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
    viewModel.stopKeepingStock()
    runCurrent()
    harness.stockDao.recordTaken(medicationId, "1")
    runCurrent()
    assertEquals(StockStopping.Running, viewModel.content().stopping)
    advanceUntilIdle()

    assertEquals(StockStopping.NotAsked, viewModel.content().stopping)
    assertEquals(StockLevel.Left(quantity("9")), viewModel.content().stock.level)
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

  private fun TestScope.collectEffects(viewModel: StockViewModel): List<StockEffect> {
    val effects = mutableListOf<StockEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }
    return effects
  }

  private fun StockViewModel.content() = assertIs<StockUiState.Content>(uiState.value)
}
