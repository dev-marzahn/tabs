package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationDetailsUpdate
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.LowStockWarning
import dev.marzahn.tabs.ui.navigation.Stock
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

private val underTenAndAHalf = LowStockSettings(warningPeriodDays = 14, warningCount = Amount.parse("10.5"))

@OptIn(ExperimentalCoroutinesApi::class)
class LowStockWarningViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val harness = StockTestHarness()
  private val savedState = SavedStateHandle()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun bothSettingsAreSavedAndTheFormGoesBackToStock() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    assertFalse(viewModel.form().interceptsBack)

    viewModel.onDaysChange("14")
    viewModel.type("10")
    viewModel.toggle(AmountFraction.Half)
    viewModel.save()
    viewModel.save()
    advanceUntilIdle()

    assertEquals(underTenAndAHalf, savedSettings(medicationId))
    assertEquals(listOf<StockFormEffect>(StockFormExit.To(Stock(medicationId))), effects)
    assertEquals(StockNotice.LowStockWarningSaved(medicationId), harness.notices.posted.value?.notice)
  }

  @Test
  fun emptyingTheCountAndItsFractionRemovesIt() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    harness.stocks.setLowStockSettings(medicationId, underTenAndAHalf)
    val viewModel = open(medicationId)
    assertEquals(TypedQuantity("10", AmountFraction.Half), viewModel.form().typed)

    viewModel.type("")
    viewModel.toggle(AmountFraction.Half)
    viewModel.save()
    advanceUntilIdle()

    assertEquals(LowStockSettings(warningPeriodDays = 14, warningCount = null), savedSettings(medicationId))
  }

  @Test
  fun aCountTheMedicationsNewFormCannotTakeStaysWhenOnlyTheDaysChange() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    harness.stocks.setLowStockSettings(medicationId, underTenAndAHalf)
    harness.medications.updateDetails(
      medicationId,
      MedicationDetailsUpdate(name = "Examplin", form = MedicationForm.Sachet, unit = "tablet"),
    )
    val viewModel = open(medicationId)

    viewModel.onDaysChange("3")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(underTenAndAHalf.copy(warningPeriodDays = 3), savedSettings(medicationId))
  }

  @Test
  fun bothErrorsShowAndEachGoesOnceItsOwnFieldChanges() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    viewModel.onDaysChange("")
    viewModel.type("0")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(setOf(StockFormField.Days, StockFormField.Quantity), viewModel.form().errors)
    assertEquals(listOf<StockFormEffect>(StockFormEffect.FocusError(StockFormField.Days)), effects)
    viewModel.onDaysChange("7")
    assertEquals(setOf(StockFormField.Quantity), viewModel.form().errors)
    viewModel.type("1")
    assertEquals(emptySet(), viewModel.form().errors)
    assertEquals(LowStockSettings(), savedSettings(medicationId))
  }

  @Test
  fun onlyWholeDaysFromOneToNinetyAreSaved() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    val viewModel = open(medicationId)

    listOf("0", "91", "-1", "1.5", "7 days", "99999999999", "٧").forEach { refused ->
      viewModel.onDaysChange(refused)
      viewModel.save()
      assertEquals(setOf(StockFormField.Days), viewModel.form().errors, refused)
    }
    assertEquals(LowStockSettings(), savedSettings(medicationId))

    listOf(1, 90).forEach { days ->
      open(medicationId).apply {
        onDaysChange("$days")
        save()
      }
      advanceUntilIdle()
      assertEquals(days, savedSettings(medicationId)?.warningPeriodDays)
    }
  }

  @Test
  fun aCountForAnAsNeededMedicationKeepsItsWarningPeriod() = runTest(testDispatcher) {
    val medicationId = harness.addExamplinWithStock("33").id
    harness.stocks.setLowStockSettings(medicationId, LowStockSettings(warningPeriodDays = 30))
    val viewModel = open(medicationId)

    viewModel.type("10")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(LowStockSettings(30, Amount.parse("10")), savedSettings(medicationId))
  }

  @Test
  fun leavingAsksOnlyWhileSomethingDiffersFromWhatIsSet() = runTest(testDispatcher) {
    val viewModel = open(harness.addDailyExamplinWithStock("33").id)
    val effects = collectEffects(viewModel)

    viewModel.onDaysChange("70")
    viewModel.close()
    assertTrue(viewModel.form().isAskingToDiscard)
    assertEquals(emptyList(), effects)

    viewModel.keepEditing()
    viewModel.onDaysChange("7")
    viewModel.close()
    assertEquals(listOf<StockFormEffect>(StockFormExit.Closed), effects)
  }

  @Test
  fun whatWasTypedOrEmptiedComesBackAfterAndroidStoppedTabs() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    harness.stocks.setLowStockSettings(medicationId, underTenAndAHalf)
    open(medicationId).apply {
      onDaysChange("3")
      onTypedChange { TypedQuantity() }
    }

    val reopened = open(medicationId).form()

    assertEquals("3", reopened.content.daysText)
    assertEquals(TypedQuantity(), reopened.typed)
    assertTrue(reopened.interceptsBack)
  }

  @Test
  fun aFailedSaveKeepsTheFormAndNeverSaysItWasSaved() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    viewModel.onDaysChange("14")
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormEffect.SaveFailed), effects)
    assertNull(harness.notices.posted.value)
    assertEquals("14", viewModel.form().content.daysText)
    assertFalse(viewModel.form().isSaving)
    assertEquals(LowStockSettings(), savedSettings(medicationId))
  }

  @Test
  fun stockStoppedMeanwhileSaysTheWarningWasNotChanged() = runTest(testDispatcher) {
    val medicationId = harness.addDailyExamplinWithStock("33").id
    val viewModel = open(medicationId)
    val effects = collectEffects(viewModel)

    harness.stocks.stop(medicationId)
    viewModel.save()
    advanceUntilIdle()

    assertEquals(listOf<StockFormEffect>(StockFormExit.To(EditMedication(medicationId))), effects)
    assertEquals(StockNotice.LowStockWarningNotChanged(medicationId), harness.notices.posted.value?.notice)
  }

  private suspend fun savedSettings(medicationId: Long) = harness.stocks.observe(medicationId).first()?.lowStockSettings

  private fun TestScope.open(medicationId: Long): LowStockWarningViewModel =
    LowStockWarningViewModel(LowStockWarning(medicationId), savedState, harness.formStore)
      .also { advanceUntilIdle() }

  private fun LowStockWarningViewModel.form() =
    assertIs<StockFormUiState.Form<LowStockWarningContent>>(uiState.value)
}
