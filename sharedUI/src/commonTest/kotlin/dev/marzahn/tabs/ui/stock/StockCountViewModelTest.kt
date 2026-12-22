package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StockCountViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val harness = StockTestHarness()
  private val savedState = SavedStateHandle()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFirstCountIsSavedWithItsFractionAndAnnounced() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    assertNull(viewModel.form().currentLevel)

    viewModel.onTextChange("12")
    viewModel.onFractionToggle(AmountFraction.Half)
    viewModel.save()
    viewModel.save()
    advanceUntilIdle()

    assertEquals(quantity("12.5"), savedCount(medicationId))
    assertEquals(listOf(StockCountEffect.Saved), effects)
    assertEquals(
      StockNotice.CountSaved(StockLevel.Left(quantity("12.5")), "tablet"),
      harness.notices.posted.value?.notice,
    )
  }

  @Test
  fun zeroIsACount() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)

    viewModel.onTextChange("0")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(StockQuantity.ZERO, savedCount(medicationId))
    assertEquals(StockNotice.CountSaved(StockLevel.NoneLeft, "tablet"), harness.notices.posted.value?.notice)
  }

  @Test
  fun aNewCountShowsWhatTabsHasAndReplacesIt() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("10").id
    harness.stockDao.recordTaken(medicationId, "1")
    val viewModel = open(medicationId)
    assertEquals(StockLevel.Left(quantity("9")), viewModel.form().currentLevel)

    viewModel.onTextChange("32")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(quantity("32"), savedCount(medicationId))
    assertEquals(StockLevel.Left(quantity("9")), viewModel.form().currentLevel)
  }

  @Test
  fun anEmptyCountIsAnErrorUntilTheFieldChanges() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.form().hasError)
    assertEquals(listOf(StockCountEffect.FocusCount), effects)
    assertNull(harness.stocks.observe(medicationId).first())

    viewModel.onTextChange("1")
    assertFalse(viewModel.form().hasError)
  }

  @Test
  fun leavingAsksOnlyWhenSomethingIsEntered() = runTest(testDispatcher) {
    val viewModel = open(harness.addExamplin().id)
    val effects = collectEffects(viewModel)
    assertFalse(viewModel.form().interceptsBack)

    viewModel.onFractionToggle(AmountFraction.Quarter)
    assertTrue(viewModel.form().interceptsBack)
    viewModel.close()
    assertTrue(viewModel.form().isAskingToDiscard)
    assertEquals(emptyList(), effects)

    viewModel.keepEditing()
    assertFalse(viewModel.form().isAskingToDiscard)
    assertEquals(AmountFraction.Quarter, viewModel.form().entry.fraction)

    viewModel.onFractionToggle(AmountFraction.Quarter)
    viewModel.close()
    assertEquals(listOf(StockCountEffect.Closed), effects)
  }

  @Test
  fun discardingClosesWithoutSaving() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.onTextChange("5")
    viewModel.close()
    viewModel.discard()
    advanceUntilIdle()

    assertEquals(listOf(StockCountEffect.Closed), effects)
    assertNull(harness.stocks.observe(medicationId).first())
  }

  @Test
  fun aFailedSaveKeepsTheFormAndCanBeTriedAgain() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("10").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.onTextChange("5")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf(StockCountEffect.SaveFailed), effects)
    assertEquals("5", viewModel.form().entry.text)
    assertFalse(viewModel.form().isSaving)
    assertEquals(quantity("10"), savedCount(medicationId))

    harness.stockDao.writeFailure = null
    viewModel.save()
    advanceUntilIdle()
    assertEquals(quantity("5"), savedCount(medicationId))
  }

  @Test
  fun whatWasEnteredComesBackAfterAndroidStoppedTabs() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    open(medicationId).apply {
      onTextChange("7")
      onFractionToggle(AmountFraction.ThreeQuarters)
    }

    assertEquals(StockCountEntry("7", AmountFraction.ThreeQuarters), open(medicationId).form().entry)
  }

  @Test
  fun aMedicationArchivedMeanwhileIsReportedGone() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.onTextChange("5")
    harness.medications.archive(medicationId)
    advanceUntilIdle()

    assertEquals(listOf(StockCountEffect.MedicationGone), effects)
    assertEquals(StockNotice.MedicationGone, harness.notices.posted.value?.notice)
    assertNull(harness.stocks.observe(medicationId).first())
  }

  @Test
  fun anUnreadableStockIsAnErrorThatCanBeClosed() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    harness.stockDao.readFailure = IllegalStateException("unreadable")
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    assertEquals(StockCountUiState.Error, viewModel.uiState.value)
    viewModel.close()
    assertEquals(listOf(StockCountEffect.Closed), effects)
  }

  private suspend fun savedCount(medicationId: Long) = harness.stocks.observe(medicationId).first()?.count

  private fun TestScope.open(medicationId: Long): StockCountViewModel =
    StockCountViewModel(medicationId, savedState, harness.stocks, harness.reader, harness.notices)
      .also { advanceUntilIdle() }

  private fun TestScope.collectEffects(viewModel: StockCountViewModel): List<StockCountEffect> {
    val effects = mutableListOf<StockCountEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }
    return effects
  }

  private fun StockCountViewModel.form() = assertIs<StockCountUiState.Form>(uiState.value)
}
