package dev.marzahn.tabs.ui.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import dev.marzahn.tabs.ui.common.ScreenReader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FocusAfterLandingTest {
  private val screenReader = RecordingScreenReader()
  private val readerFocus = MutableStateFlow(ReaderFocus.NotOnScreen)
  private val focus = FocusAfterLanding(screenReader, readerFocus)
  private var isScreenInFront by mutableStateOf(false)
  private var requests = 0

  @Test
  fun afterEachPromptTheFocusMovesOnceTheReaderHasLandedAndTheWordsComeOnceItHasFollowed() = runTest {
    repeat(2) { earlierPrompts ->
      readerFocus.value = ReaderFocus.NotOnScreen
      launch { focus.moveThenSay("Locked") { requests++ } }
      runCurrent()
      assertTrue(focus.isLanding)
      assertEquals(earlierPrompts, requests)

      land(ReaderFocus.OnAnotherItem)
      assertFalse(focus.isLanding)
      assertEquals(earlierPrompts + 1, requests)
      assertEquals(earlierPrompts, screenReader.said.size)

      land(ReaderFocus.OnFocusedItem)
      assertEquals(earlierPrompts + 1, screenReader.said.size)
    }
  }

  @Test
  fun aPromptThatClosesBeforeTheReaderEnteredItIsAnsweredWithoutANewLanding() = runTest {
    readerFocus.value = ReaderFocus.OnFocusedItem
    launch { focus.moveThenSay("Locked") { requests++ } }
    runCurrent()

    assertEquals(1, requests)
    assertEquals(listOf("Locked"), screenReader.said)
  }

  @Test
  fun theWordsAreSaidEvenIfTheReaderNeverFollows() = runTest {
    readerFocus.value = ReaderFocus.OnAnotherItem
    launch { focus.moveThenSay("Locked") { requests++ } }
    advanceUntilIdle()

    assertEquals(listOf("Locked"), screenReader.said)
  }

  @Test
  fun aReaderThatNeverLandsStillGetsTheWordsAndLeavesTheButtonFocusable() = runTest {
    launch { focus.moveThenSay("Locked") { requests++ } }
    advanceUntilIdle()

    assertEquals(listOf("Locked"), screenReader.said)
    assertFalse(focus.isLanding)
  }

  @Test
  fun closingTheDialogTabsWasUnlockedOntoDoesNotMoveTheFocusToTheTitle() = runTest {
    launchTitleMove()
    advanceUntilIdle()

    isScreenInFront = true
    land(ReaderFocus.OnAnotherItem)

    assertEquals(0, requests)
  }

  @Test
  fun aDialogThatOpensBeforeTheReaderHasLandedEndsTheMoveToTheTitle() = runTest {
    isScreenInFront = true
    launchTitleMove()
    isScreenInFront = false
    applyState()

    isScreenInFront = true
    land(ReaderFocus.OnAnotherItem)

    assertEquals(0, requests)
  }

  @Test
  fun aPromptStillClosingWhenTabsUnlocksDoesNotEndTheMoveToTheTitle() = runTest {
    launchTitleMove()

    isScreenInFront = true
    applyState()
    assertEquals(0, requests)
    land(ReaderFocus.OnAnotherItem)

    assertEquals(1, requests)
  }

  private fun TestScope.launchTitleMove() {
    launch { focus.moveWhile(isInFront = { isScreenInFront }) { requests++ } }
    applyState()
  }

  private fun TestScope.land(on: ReaderFocus) {
    readerFocus.value = on
    applyState()
  }

  private fun TestScope.applyState() {
    Snapshot.sendApplyNotifications()
    runCurrent()
  }
}

private class RecordingScreenReader : ScreenReader {
  val said = mutableListOf<String>()
  override val isExploringByTouch = true

  override fun moveToFocusedItem() = Unit

  override fun announce(text: String) {
    said += text
  }
}
