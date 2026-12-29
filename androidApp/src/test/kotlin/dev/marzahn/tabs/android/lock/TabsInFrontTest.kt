package dev.marzahn.tabs.android.lock

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class TabsInFrontTest {
  private val isPromptOpen = MutableStateFlow(false)
  private var windows = TabsWindows(isInSplitScreen = false, isTopResumed = true, hasFocus = true)
  private val answers = mutableListOf<Boolean>()

  @Test
  fun theShadePutsTabsBehindAtOnceUntilItIsGone() = runTest {
    val inFront = startInFront()

    inFront.focusChanged(hasFocus = false)
    runCurrent()
    assertEquals(listOf(false, true), answers)

    inFront.focusChanged(hasFocus = true)
    runCurrent()
    assertEquals(listOf(false, true, false), answers)
  }

  @Test
  fun aShadeInFrontAsThePromptClosesPutsTabsBehindUntilTheShadeIsGone() = runTest {
    val inFront = startInFront()
    isPromptOpen.value = true
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(1.minutes)
    assertEquals(listOf(false), answers)

    isPromptOpen.value = false
    advanceTimeBy(1.minutes)
    assertEquals(listOf(false, true), answers)

    inFront.focusChanged(hasFocus = true)
    runCurrent()
    assertEquals(listOf(false, true, false), answers)
  }

  @Test
  fun aPromptThatClosesWithNothingElseInFrontDoesNotPutTabsBehind() = runTest {
    val inFront = startInFront()
    isPromptOpen.value = true
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(1.minutes)

    isPromptOpen.value = false
    advanceTimeBy(600.milliseconds)
    inFront.focusChanged(hasFocus = true)
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  @Test
  fun aTurnedScreenThatGetsTheFocusLateAndLosesItForAMomentDoesNotPutTabsBehind() = runTest {
    val inFront = startInFront()

    inFront.screenCreated()
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(600.milliseconds)
    inFront.focusChanged(hasFocus = true)
    advanceTimeBy(20.milliseconds)
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(150.milliseconds)
    inFront.focusChanged(hasFocus = true)
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  @Test
  fun aNewWindowOfTabsThatIsSlowToTakeTheFocusDoesNotPutTabsBehind() = runTest {
    val inFront = startInFront()

    inFront.newerWindowOpened()
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(300.milliseconds)
    inFront.focusChanged(hasFocus = true)
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  @Test
  fun aTurnedScreenWithADialogThatGetsTheFocusLateDoesNotPutTabsBehind() = runTest {
    val inFront = startInFront()

    inFront.screenCreated()
    inFront.newerWindowOpened()
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(600.milliseconds)
    inFront.focusChanged(hasFocus = true)
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  @Test
  fun tabsIsBehindOnceItsNewWindowDidNotTakeTheFocus() = runTest {
    val inFront = startInFront()

    inFront.newerWindowOpened()
    inFront.focusChanged(hasFocus = false)
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false, true), answers)
  }

  @Test
  fun startingTabsAgainWhileItIsInFrontDoesNotPutItBehind() = runTest {
    val inFront = startInFront()

    windows = windows.copy(isTopResumed = false)
    inFront.look()
    windows = windows.copy(isTopResumed = true)
    inFront.look()
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  private fun TabsInFront.focusChanged(hasFocus: Boolean) {
    windows = windows.copy(hasFocus = hasFocus)
    look()
  }

  private fun TestScope.startInFront(): TabsInFront {
    val inFront = TabsInFront(backgroundScope, isPromptOpen, testTimeSource) { windows }
    backgroundScope.launch { inFront.isTabsBehind.toList(answers) }
    runCurrent()
    return inFront
  }
}
