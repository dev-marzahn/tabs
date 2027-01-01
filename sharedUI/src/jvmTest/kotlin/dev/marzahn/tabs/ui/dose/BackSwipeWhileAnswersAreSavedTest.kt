package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class BackSwipeWhileAnswersAreSavedTest {
  private val doses = TwoDosesToAnswer()
  private val backSwipe = doses.screens.backSwipe

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    doses.harness.viewModelStore.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun theScreenDoesNotFollowItAndOneTakenBackDoesNothing() = runComposeUiTest {
    doses.openAtEight()
    val saves = doses.takeBothHeldUp()

    backSwipe.halfway()
    onNodeWithText("Today").assertDoesNotExist()
    backSwipe.takeBack()
    saves.forEach { it.complete(Unit) }
    advanceToTheEnd()

    assertEquals(doses.eightOClock, doses.screens.navigator.currentRoute)
  }

  @Test
  fun itCountsAsBackWhenTheAnswersAreSavedDuringIt() = runComposeUiTest {
    doses.openAtEight()
    val saves = doses.takeBothHeldUp()

    backSwipe.halfway()
    saves.forEach { it.complete(Unit) }
    advance(SWITCH_MILLIS)
    assertEquals(2, doses.savedAnswers().size)
    onNodeWithText("Today").assertDoesNotExist()
    backSwipe.finish()
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
  }
}
