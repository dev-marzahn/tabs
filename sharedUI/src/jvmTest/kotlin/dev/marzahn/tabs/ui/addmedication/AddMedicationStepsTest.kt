package dev.marzahn.tabs.ui.addmedication

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AddMedicationStepsTest {
  private val harness = AddMedicationHarness()
  private val viewModel = harness.viewModel
  private val backSwipe = BackSwipe()
  private var timesClosed = 0

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aDoubleTapOnBackInDetailsOnlyReturnsToTheSearch() = runComposeUiTest {
    showDetails()
    val back = onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.center

    onRoot().performTouchInput { click(back) }
    advance(MID_CHANGE_MILLIS)
    onRoot().performTouchInput { click(back) }
    advanceToTheEnd()

    onNodeWithContentDescription("Search").assertExists()
    onNodeWithText("Discard this medication?").assertDoesNotExist()
    assertEquals(0, timesClosed)
  }

  @Test
  fun detailsStayStillUnderABackSwipeWhileTheMedicationIsBeingSaved() = runComposeUiTest {
    showDetails()
    harness.scheduleDao.onBeforeTransaction = { awaitCancellation() }
    fillValidTablet(viewModel)
    viewModel.onEvent(AddMedicationEvent.Save)
    assertTrue(viewModel.uiState.value.isSaving)
    advanceToTheEnd()

    backSwipe.halfway()

    onNodeWithContentDescription("Search").assertDoesNotExist()
  }

  private fun ComposeUiTest.showDetails() {
    mainClock.autoAdvance = false
    viewModel.choose(MedicationChoice("Examplin"))
    setContent {
      backSwipe.Provide {
        ProvideScreenTitleFocus {
          TabsTheme {
            AddMedicationScreen(
              onClose = { timesClosed++ },
              onSaveComplete = {},
              viewModel = viewModel,
              search = { emptyList() },
            )
          }
        }
      }
    }
    advanceToTheEnd()
  }
}
