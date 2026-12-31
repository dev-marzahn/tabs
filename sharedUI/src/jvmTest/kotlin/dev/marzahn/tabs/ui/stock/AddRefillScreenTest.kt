package dev.marzahn.tabs.ui.stock

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.test.RecreatableScreen
import dev.marzahn.tabs.ui.test.hasError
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

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AddRefillScreenTest {
  private val testDispatcher = UnconfinedTestDispatcher()
  private val harness = StockTestHarness()
  private val backSwipe = BackSwipe()
  private val screen = RecreatableScreen()
  private var timesLeft = 0

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun savingWithNothingPickedTakesTheScreenReaderToTheFirstSize() = onTheFormWithPacksOf("56 tablet", "28 tablet") {
    onNodeWithText("28 tablets").assertIsNotSelected().assert(hasRole(Role.RadioButton))

    onNodeWithText("Save").performClick()

    onNodeWithText("28 tablets").assertIsFocused().assert(hasError("Choose a pack size or another quantity."))
    onNodeWithText("Choose a pack size or another quantity.").assertExists()

    onNodeWithText("28 tablets").performClick()

    onNodeWithText("28 tablets").assertIsSelected()
    onNodeWithText("Choose a pack size or another quantity.").assertDoesNotExist()
  }

  @Test
  fun anotherQuantityIsAskedForInTheMedicationsUnit() = onTheFormWithPacksOf("28 tablet") {
    onNodeWithText("Another quantity").performClick()

    onNodeWithContentDescription("Quantity, in tablets").assertIsFocused()
    onNodeWithText("Enter how much you're adding.").assertExists()

    onNodeWithText("Save").performClick()

    onNodeWithContentDescription("Quantity, in tablets").assert(hasError("Enter a quantity more than 0."))

    onNodeWithText("28 tablets").performClick()
    onNodeWithText("Another quantity").performClick()

    onNodeWithContentDescription("Quantity, in tablets").assertIsFocused()
  }

  @Test
  fun aTypedQuantityStaysButDoesNotTakeTheFocusAgainWhenTheScreenIsCreatedAgain() = onTheFormWithPacksOf("28 tablet") {
    onNodeWithText("Another quantity").performClick()
    onNodeWithContentDescription("Quantity, in tablets").assertIsFocused().performTextInput("12")

    screen.recreate(this)

    onNodeWithText("Another quantity").assertIsSelected()
    onNodeWithContentDescription("Quantity, in tablets").assert(hasText("12")).assertIsNotFocused()
  }

  @Test
  fun withoutPackSizesTheFormSaysSoAndAsksForAQuantity() = onTheFormWithPacksOf {
    onNodeWithContentDescription("Quantity, in tablets").assertIsFocused()
    onNodeWithText("Tabs has no pack size to offer for this medication. Enter how much you're adding.").assertExists()
    onNodeWithText("Another quantity").assertDoesNotExist()
  }

  @Test
  fun aFailedSaveSaysStockHasNotChanged() = onTheFormWithPacksOf("28 tablet") {
    harness.stockDao.writeFailure = IllegalStateException("disk full")
    onNodeWithText("28 tablets").performClick()

    onNodeWithText("Save").performClick()

    onNodeWithText("Tabs couldn't add this refill. Your stock hasn't changed. The phone's storage may be full.")
      .assertExists()
  }

  @Test
  fun aBackSwipeLeavesAnUntouchedFormAndAsksOnceAPackIsPicked() = onTheFormWithPacksOf("28 tablet") {
    backSwipe.allTheWay()
    assertEquals(1, timesLeft)

    onNodeWithText("28 tablets").performClick()
    backSwipe.allTheWay()

    onNodeWithText("Discard this refill?").assertExists()
    assertEquals(1, timesLeft)
  }

  @Test
  fun aBackSwipeDoesNothingWhileTheRefillIsBeingSaved() = onTheFormWithPacksOf("28 tablet") {
    harness.scheduleDao.onBeforeTransaction = { awaitCancellation() }
    onNodeWithText("28 tablets").performClick()
    onNodeWithText("Save").performClick()

    backSwipe.allTheWay()

    onNodeWithText("Discard this refill?").assertDoesNotExist()
    assertEquals(0, timesLeft)
  }

  private fun onTheFormWithPacksOf(vararg packSizes: String, test: ComposeUiTest.() -> Unit) =
    runComposeUiTestOnAPhoneSetTo(Locale.UK) {
      val viewModel = AddRefillViewModel(
        AddRefill(harness.addExamplinWithStock("5").id),
        SavedStateHandle(),
        PackSizeFinder(lazyOf(catalogueWithPacksOf(*packSizes)), testDispatcher),
        harness.formStore,
      )
      setContent {
        backSwipe.Provide {
          ProvideScreenTitleFocus {
            TabsTheme {
              SystemBackHandler(isEnabled = true, onBack = { timesLeft++ })
              screen.Provide {
                StockFormScreen(StockFormTexts.Refill, viewModel, sectionSpacing = 0.dp, onExit = {}) { form, focus ->
                  AddRefillFields(
                    form,
                    focus[StockFormField.Quantity],
                    viewModel::onChoose,
                    viewModel::onTypedChange,
                  )
                }
              }
            }
          }
        }
      }
      test()
    }

  private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
}
