package dev.marzahn.tabs.ui.addmedication

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.FRAME_MILLIS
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SWITCH_FRAMES = 6

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.isShown(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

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

  @Test
  fun theSaveButtonWaitsForTheForm() = runComposeUiTest {
    showScreen()

    viewModel.choose(MedicationChoice("Examplin"))
    repeat(SWITCH_FRAMES) {
      advance(FRAME_MILLIS)
      if (isShown("Save")) assertTrue(isShown("Strength (optional)"), "Save came before the form")
    }

    assertTrue(isShown("Save"))
  }

  @Test
  fun withAnimationsOffTheSaveButtonComesAndGoesWithTheForm() =
    runComposeUiTest(ComposeUiTestConfig(effectContext = AnimationsOff)) {
      showScreen()

      viewModel.choose(MedicationChoice("Examplin"))
      assertSaveStaysWithTheForm()
      assertTrue(isShown("Save"))

      viewModel.onEvent(AddMedicationEvent.RequestClose)
      assertSaveStaysWithTheForm()
      assertFalse(isShown("Save"))

      viewModel.choose(MedicationChoice("Examplin"))
      advanceToTheEnd()
      backSwipe.halfway()
      backSwipe.finish()
      assertSaveStaysWithTheForm()
      assertFalse(isShown("Save"))
    }

  private fun ComposeUiTest.assertSaveStaysWithTheForm() = repeat(SWITCH_FRAMES) {
    advance(FRAME_MILLIS)
    assertEquals(isShown("Strength (optional)"), isShown("Save"), "Save and the form were apart")
  }

  @Test
  fun theSaveButtonGoesOnceWhenDetailsAreLeftBeforeTheyHaveOpened() = runComposeUiTest {
    showScreen()
    viewModel.choose(MedicationChoice("Examplin"))
    advance(MID_CHANGE_MILLIS)

    viewModel.onEvent(AddMedicationEvent.RequestClose)
    val saveShown = List(SWITCH_FRAMES) {
      advance(FRAME_MILLIS)
      isShown("Save")
    }

    assertEquals(saveShown.sortedDescending(), saveShown)
    assertFalse(saveShown.last())
  }

  @Test
  fun theSaveButtonStaysUnderABackSwipeUntilTheFingerLetsGo() = runComposeUiTest {
    showDetails()

    backSwipe.halfway()
    assertTrue(isShown("Save"))

    backSwipe.finish()
    advanceToTheEnd()
    assertFalse(isShown("Save"))
  }

  private fun ComposeUiTest.showDetails() {
    viewModel.choose(MedicationChoice("Examplin"))
    showScreen()
  }

  private fun ComposeUiTest.showScreen() {
    mainClock.autoAdvance = false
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
