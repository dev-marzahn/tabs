package dev.marzahn.tabs.ui.stock

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.LowStockWarning
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val DAYS = "Warn under this many days"
private const val COUNT = "Warn under this count, in tablets"

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class LowStockWarningScreenTest {
  private val harness = StockTestHarness()
  private val backSwipe = BackSwipe()
  private var timesLeft = 0

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun theFormOpensOnWhatIsSetWithoutTakingFocus() = onTheFormOf({ addDailyExamplinWithStock("33") }) {
    onNodeWithText("33 tablets left").assertExists()
    onNodeWithContentDescription(DAYS).assertTextContains("7").assertIsNotFocused()
    onNodeWithContentDescription(COUNT).assertIsNotFocused()
    onNodeWithText("Counted from the schedule, with today as the first day.").assertExists()
    onNodeWithText("Leave this empty for no count.").assertExists()
  }

  @Test
  fun savingWithBothWrongReadsBothErrorsAndGoesToTheFirst() = onTheFormOf({ addDailyExamplinWithStock("33") }) {
    onNodeWithContentDescription(DAYS).performTextReplacement("91")
    onNodeWithContentDescription(COUNT).performTextReplacement("0")

    onNodeWithText("Save").performClick()

    onNodeWithContentDescription(DAYS).assertIsFocused()
      .assert(hasError("Enter a whole number of days from 1 to 90."))
    onNodeWithContentDescription(COUNT).assert(hasError("Enter a quantity more than 0, or leave this empty."))
  }

  @Test
  fun anAsNeededMedicationIsAskedOnlyForACount() = onTheFormOf({ addExamplinWithStock("33") }) {
    onNodeWithContentDescription(DAYS).assertDoesNotExist()
    onNodeWithContentDescription(COUNT).assertExists()
    onNodeWithText("This medication is taken as needed, so there are no days to count.", substring = true)
      .assertExists()
  }

  @Test
  fun aFailedSaveSaysNothingChanged() = onTheFormOf({ addDailyExamplinWithStock("33") }) {
    harness.stockDao.writeFailure = IllegalStateException("disk full")

    onNodeWithText("Save").performClick()

    onNodeWithText("Tabs couldn't save this warning. Nothing changed. The phone's storage may be full.").assertExists()
  }

  @Test
  fun aBackSwipeLeavesTheFormAsItWasAndAsksOnceSomethingChanged() = onTheFormOf({ addDailyExamplinWithStock("33") }) {
    backSwipe.allTheWay()
    assertEquals(1, timesLeft)

    onNodeWithContentDescription(DAYS).performTextReplacement("10")
    backSwipe.allTheWay()

    onNodeWithText("Discard your changes?").assertExists()
    assertEquals(1, timesLeft)
  }

  @Test
  fun aBackSwipeDoesNothingWhileTheWarningIsBeingSaved() = onTheFormOf({ addDailyExamplinWithStock("33") }) {
    harness.scheduleDao.onBeforeTransaction = { awaitCancellation() }
    onNodeWithContentDescription(DAYS).performTextReplacement("10")
    onNodeWithText("Save").performClick()

    backSwipe.allTheWay()

    onNodeWithText("Discard your changes?").assertDoesNotExist()
    assertEquals(0, timesLeft)
  }

  private fun onTheFormOf(
    addMedication: suspend StockTestHarness.() -> Medication,
    test: ComposeUiTest.() -> Unit,
  ) = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val route = LowStockWarning(harness.addMedication().id)
    val viewModel = LowStockWarningViewModel(route, SavedStateHandle(), harness.formStore)
    setContent {
      backSwipe.Provide {
        ProvideScreenTitleFocus {
          TabsTheme {
            SystemBackHandler(isEnabled = true, onBack = { timesLeft++ })
            StockFormScreen(StockFormTexts.LowStockWarning, viewModel, sectionSpacing = 0.dp, onExit = {}) {
                form, errorFocus ->
              LowStockWarningFields(form, errorFocus, viewModel::onDaysChange, viewModel::onTypedChange)
            }
          }
        }
      }
    }
    test()
  }

  private fun hasError(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.Error, text)
}
