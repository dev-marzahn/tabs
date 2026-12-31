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
import kotlinx.coroutines.test.runCurrent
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
import kotlin.time.Duration.Companion.seconds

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
    assertNull(viewModel.form().content.currentLevel)

    viewModel.type("12")
    viewModel.toggle(AmountFraction.Half)
    viewModel.save()
    viewModel.save()
    advanceUntilIdle()

    assertEquals(quantity("12.5"), savedCount(medicationId))
    assertEquals(listOf<StockFormEffect>(StockFormExit.Saved), effects)
    assertEquals(
      StockNotice.CountSaved(StockLevel.Left(quantity("12.5")), "tablet"),
      harness.notices.posted.value?.notice,
    )
  }

  @Test
  fun zeroIsACount() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)

    viewModel.type("0")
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
    assertEquals(StockLevel.Left(quantity("9")), viewModel.form().content.currentLevel)

    viewModel.type("32")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(quantity("32"), savedCount(medicationId))
    assertEquals(StockLevel.Left(quantity("9")), viewModel.form().content.currentLevel)
  }

  @Test
  fun anEmptyCountIsAnErrorUntilTheFieldChanges() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.form().hasError)
    assertEquals(listOf<StockFormEffect>(StockFormEffect.FocusError), effects)
    assertNull(harness.stocks.observe(medicationId).first())

    viewModel.type("1")
    assertFalse(viewModel.form().hasError)
  }

  @Test
  fun leavingAsksOnlyWhenSomethingIsEntered() = runTest(testDispatcher) {
    val viewModel = open(harness.addExamplin().id)
    val effects = collectEffects(viewModel)
    assertFalse(viewModel.form().interceptsBack)

    viewModel.toggle(AmountFraction.Quarter)
    assertTrue(viewModel.form().interceptsBack)
    viewModel.close()
    assertTrue(viewModel.form().isAskingToDiscard)
    assertEquals(emptyList(), effects)

    viewModel.keepEditing()
    assertFalse(viewModel.form().isAskingToDiscard)
    assertEquals(AmountFraction.Quarter, viewModel.form().typed.fraction)

    viewModel.toggle(AmountFraction.Quarter)
    viewModel.close()
    assertEquals(listOf<StockFormEffect>(StockFormExit.Closed), effects)
  }

  @Test
  fun discardingClosesWithoutSaving() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.type("5")
    viewModel.close()
    viewModel.discard()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormExit.Closed), effects)
    assertNull(harness.stocks.observe(medicationId).first())
  }

  @Test
  fun aFailedSaveKeepsTheFormAndCanBeTriedAgain() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("10").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.type("5")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormEffect.SaveFailed), effects)
    assertEquals("5", viewModel.form().typed.text)
    assertFalse(viewModel.form().isSaving)
    assertEquals(quantity("10"), savedCount(medicationId))

    harness.stockDao.writeFailure = null
    viewModel.save()
    advanceUntilIdle()
    assertEquals(quantity("5"), savedCount(medicationId))
  }

  @Test
  fun aDoseTakenDuringAFailedSaveShowsInTheForm() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("10").id
    val viewModel = open(medicationId)
    harness.stockDao.writeFailure = IllegalStateException("disk full")
    harness.stockDao.deleteDuration = 1.seconds

    viewModel.type("5")
    viewModel.save()
    runCurrent()
    harness.stockDao.recordTaken(medicationId, "1")
    advanceUntilIdle()

    assertEquals(StockLevel.Left(quantity("9")), viewModel.form().content.currentLevel)
    assertEquals("5", viewModel.form().typed.text)
  }

  @Test
  fun whatWasEnteredComesBackAfterAndroidStoppedTabs() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    open(medicationId).apply {
      type("7")
      toggle(AmountFraction.ThreeQuarters)
    }

    assertEquals(TypedQuantity("7", AmountFraction.ThreeQuarters), open(medicationId).form().typed)
  }

  @Test
  fun aMedicationArchivedMeanwhileIsReportedGone() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.type("5")
    harness.medications.archive(medicationId)
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormExit.MedicationGone), effects)
    assertEquals(StockNotice.MedicationGone, harness.notices.posted.value?.notice)
    assertNull(harness.stocks.observe(medicationId).first())
  }

  @Test
  fun anUnreadableStockIsAnErrorThatCanBeClosed() = runTest(testDispatcher) {
    val medicationId = harness.addExamplin().id
    harness.stockDao.readFailure = IllegalStateException("unreadable")
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    assertEquals(StockFormUiState.Error, viewModel.uiState.value)
    viewModel.close()
    assertEquals(listOf<StockFormEffect>(StockFormExit.Closed), effects)
  }

  private suspend fun savedCount(medicationId: Long) = harness.stocks.observe(medicationId).first()?.count

  private fun TestScope.open(medicationId: Long): StockCountViewModel =
    StockCountViewModel(medicationId, harness.stocks, savedState, harness.reader, harness.notices)
      .also { advanceUntilIdle() }

  private fun TestScope.collectEffects(viewModel: StockCountViewModel): List<StockFormEffect> {
    val effects = mutableListOf<StockFormEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }
    return effects
  }

  private fun StockCountViewModel.type(text: String) = onTypedChange { it.copy(text = text) }

  private fun StockCountViewModel.toggle(fraction: AmountFraction) = onTypedChange { it.toggling(fraction) }

  private fun StockCountViewModel.form() = assertIs<StockFormUiState.Form<StockCountContent>>(uiState.value)
}
