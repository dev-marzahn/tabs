package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class InputsWithinOneFrameTest {
  private val harness = StockTestHarness()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFractionTappedRightAfterTypingKeepsWhatWasTyped() = runComposeUiTest {
    val viewModel = showCountForm()

    typeCount("12")
    tapHalf()

    assertEquals(TypedQuantity("12", AmountFraction.Half), viewModel.typed())
  }

  @Test
  fun typingRightAfterTappingAFractionKeepsTheFraction() = runComposeUiTest {
    val viewModel = showCountForm()

    tapHalf()
    typeCount("12")

    assertEquals(TypedQuantity("12", AmountFraction.Half), viewModel.typed())
  }

  private suspend fun ComposeUiTest.showCountForm(): StockCountViewModel {
    val medicationId = harness.addExamplin().id
    val viewModel =
      StockCountViewModel(medicationId, harness.stocks, SavedStateHandle(), harness.reader, harness.notices)
    setContent {
      val state by viewModel.uiState.collectAsState()
      TabsTheme {
        Column {
          (state as? StockFormUiState.Form)?.let { StockCountFields(it, FocusRequester(), viewModel::onTypedChange) }
        }
      }
    }
    typeCount("1")
    waitForIdle()
    mainClock.autoAdvance = false
    return viewModel
  }

  private fun ComposeUiTest.typeCount(text: String) = onNode(hasSetTextAction()).performTextReplacement(text)

  private fun ComposeUiTest.tapHalf() =
    onNodeWithContentDescription("Add a half").performSemanticsAction(SemanticsActions.OnClick)

  private fun StockCountViewModel.typed() = assertIs<StockFormUiState.Form<StockCountContent>>(uiState.value).typed
}
