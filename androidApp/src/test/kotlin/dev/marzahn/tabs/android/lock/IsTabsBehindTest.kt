package dev.marzahn.tabs.android.lock

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class IsTabsBehindTest {
  private val inFront = MutableStateFlow(InFront.Tabs)
  private val answers = mutableListOf<Boolean>()

  @Test
  fun somethingElseInFrontPutsTabsBehindAtOnce() = runTest {
    listen()

    inFront.value = InFront.SomethingElse
    runCurrent()
    assertEquals(listOf(false, true), answers)

    inFront.value = InFront.Tabs
    runCurrent()
    assertEquals(listOf(false, true, false), answers)
  }

  @Test
  fun aWindowOfTabsThatIsSlowToTakeTheFocusDoesNotPutTabsBehind() = runTest {
    listen()

    inFront.value = InFront.TabsAnyMoment
    advanceTimeBy(300.milliseconds)
    inFront.value = InFront.Tabs
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  @Test
  fun tabsIsBehindOnceNoWindowOfItsOwnTookTheFocus() = runTest {
    listen()

    inFront.value = InFront.TabsAnyMoment
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false, true), answers)
  }

  @Test
  fun startingTabsAgainWhileItIsInFrontDoesNotPutItBehind() = runTest {
    listen()

    inFront.value = InFront.SomethingElse
    inFront.value = InFront.Tabs
    advanceTimeBy(1.minutes)

    assertEquals(listOf(false), answers)
  }

  private fun TestScope.listen() {
    backgroundScope.launch { inFront.isTabsBehind().toList(answers) }
    runCurrent()
  }
}
