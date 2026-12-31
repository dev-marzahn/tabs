package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

private val twentyEight = RefillChoice.Pack(Amount.parse("28"))

@OptIn(ExperimentalCoroutinesApi::class)
class AddRefillViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val harness = StockTestHarness()
  private val savedState = SavedStateHandle()
  private var catalogue = lazyOf(catalogueWithPacksOf("56 tablet", "28 tablet"))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aPickedPackIsAddedOnceHoweverOftenSaveIsTapped() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    assertEquals(listOf(Amount.parse("28"), Amount.parse("56")), viewModel.content().packSizes)
    assertNull(viewModel.content().choice)
    assertNull(viewModel.form().afterRefill)

    viewModel.onChoose(twentyEight)
    assertEquals(StockLevel.Left(quantity("33")), viewModel.form().afterRefill?.level)
    viewModel.save()
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf(Amount.parse("28")), refills(medicationId))
    assertEquals(listOf<StockFormEffect>(StockFormExit.Saved), effects)
    assertEquals(
      StockNotice.Changed(medicationId, StockChange.RefillAdded, StockLevel.Left(quantity("33")), "tablet"),
      harness.notices.posted.value?.notice,
    )
  }

  @Test
  fun anotherQuantityIsTypedAndKeptWhileAPackIsPicked() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)

    viewModel.onChoose(RefillChoice.AnotherQuantity)
    viewModel.type("7")
    viewModel.toggle(AmountFraction.Half)
    viewModel.onChoose(twentyEight)
    assertEquals(StockLevel.Left(quantity("33")), viewModel.form().afterRefill?.level)

    viewModel.onChoose(RefillChoice.AnotherQuantity)
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf(Amount.parse("7.5")), refills(medicationId))
  }

  @Test
  fun aQuantityCanBeTypedWhenTheCatalogueCannotBeRead() = runTest(testDispatcher) {
    catalogue = lazy { error("damaged") }
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)
    assertEquals(RefillChoice.AnotherQuantity, viewModel.content().choice)

    viewModel.type("28")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf(Amount.parse("28")), refills(medicationId))
  }

  @Test
  fun nothingIsSavedWithoutAChoiceOrWithoutAQuantityMoreThanZero() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.save()
    assertTrue(viewModel.form().hasError)
    viewModel.onChoose(RefillChoice.AnotherQuantity)
    assertFalse(viewModel.form().hasError)

    viewModel.type("0")
    viewModel.save()
    assertTrue(viewModel.form().hasError)
    viewModel.type("1")
    assertFalse(viewModel.form().hasError)
    advanceUntilIdle()

    assertEquals(List<StockFormEffect>(2) { StockFormEffect.FocusError }, effects)
    assertEquals(emptyList(), refills(medicationId))
  }

  @Test
  fun bothFactsFollowADoseAnsweredMeanwhile() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("1").id
    val viewModel = open(medicationId)
    viewModel.onChoose(twentyEight)

    repeat(2) { harness.stockDao.recordTaken(medicationId, "1") }
    advanceUntilIdle()

    assertEquals(StockLevel.TakenBeyondCount(quantity("1")), viewModel.content().stock.level)
    assertEquals(StockLevel.Left(quantity("27")), viewModel.form().afterRefill?.level)
    assertEquals(twentyEight, viewModel.content().choice)
  }

  @Test
  fun aFailedSaveKeepsTheChoiceAndNeverSaysItWasAdded() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.onChoose(twentyEight)
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormEffect.SaveFailed), effects)
    assertNull(harness.notices.posted.value)
    assertEquals(twentyEight, viewModel.content().choice)
    assertFalse(viewModel.form().isSaving)
  }

  @Test
  fun stockStoppedMeanwhileEndsTheFormAndSaysNothingWasAdded() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.onChoose(twentyEight)
    harness.stocks.stop(medicationId)
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormExit.StockStopped), effects)
    assertEquals(StockNotice.RefillNotAdded(medicationId), harness.notices.posted.value?.notice)
  }

  @Test
  fun whatWasPickedAndTypedComesBackAfterAndroidStoppedTabs() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    open(medicationId).apply {
      onChoose(RefillChoice.AnotherQuantity)
      type("7")
    }
    open(medicationId).apply {
      assertEquals(RefillChoice.AnotherQuantity, content().choice)
      onChoose(twentyEight)
    }

    val reopened = open(medicationId)
    assertEquals(twentyEight, reopened.content().choice)
    assertEquals("7", reopened.form().typed.text)
    assertTrue(reopened.form().interceptsBack)
  }

  @Test
  fun aPickedPackNoLongerOfferedIsNotPicked() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("5").id
    open(medicationId).onChoose(twentyEight)
    catalogue = lazyOf(catalogueWithPacksOf("56 tablet"))

    val reopened = open(medicationId)

    assertNull(reopened.content().choice)
    assertFalse(reopened.form().interceptsBack)
  }

  private suspend fun refills(medicationId: Long) =
    harness.stocks.observe(medicationId).first()?.refillsNewestFirst?.map { it.quantity }

  private fun TestScope.open(medicationId: Long): AddRefillViewModel = AddRefillViewModel(
    medicationId,
    savedState,
    PackSizeFinder(catalogue, testDispatcher),
    harness.stocks,
    harness.reader,
    harness.notices,
  ).also { advanceUntilIdle() }

  private fun AddRefillViewModel.form() = assertIs<StockFormUiState.Form<AddRefillContent>>(uiState.value)

  private fun AddRefillViewModel.content() = form().content
}
