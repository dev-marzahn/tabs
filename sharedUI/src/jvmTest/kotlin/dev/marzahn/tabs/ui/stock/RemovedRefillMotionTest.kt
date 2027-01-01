package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.FRAME_MILLIS
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertBetween
import dev.marzahn.tabs.ui.navigation.assertClose
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

private const val FRAMES_OF_A_CHANGE = 40
private const val NEW_COUNT = "Enter a new count"
private const val WARNING = "Low stock warning"
private const val REFILLS = "Refills since this count"
private const val STOP = "Stop keeping stock"
private const val NONE_ADDED = "None added yet."

private val countedAt = Instant.parse("2026-12-14T09:00:00Z")
private val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")

@OptIn(ExperimentalTestApi::class)
class RemovedRefillMotionTest {
  private var content by mutableStateOf(content(left = "33", refills = listOf("28", "2")))

  @Test
  fun whatIsBelowARemovedRefillClosesUp() = runWithStock {
    val before = topOf(STOP)
    content = content(left = "31", refills = listOf("28"))
    advance(MID_CHANGE_MILLIS)
    val onItsWay = topOf(STOP)
    advanceToTheEnd()

    assertBetween(topOf(STOP), before, onItsWay)
  }

  @Test
  fun noneAddedYetFadesInWholeOnceTheLastRefillIsGone() = runWithStock {
    content = content(left = "31", refills = listOf("28"))
    advanceToTheEnd()
    val row = onNodeWithContentDescription("28 tablets, added", substring = true).fetchSemanticsNode().boundsInRoot
    val stopBefore = topOf(STOP)
    content = content(left = "3", refills = emptyList())
    val frames = List(FRAMES_OF_A_CHANGE) {
      advance(FRAME_MILLIS)
      val pixels = onRoot().captureToImage().toPixelMap()
      FrameOfTheLastRemoval(
        rowColour = pixels[row.center.x.roundToInt(), row.top.roundToInt() + 2],
        isTextVisible = isVisible(NONE_ADDED),
        stopTop = topOf(STOP),
      )
    }
    val end = frames.last()
    val firstWithoutRow = frames.first { it.rowColour == end.rowColour }

    assertFalse(firstWithoutRow.isTextVisible, "The text came while the row was still there")
    assertTrue(end.isTextVisible)
    val stopTops = listOf(stopBefore) + frames.map { it.stopTop }
    assertTrue(stopTops.zipWithNext().all { (top, next) -> next <= top + 1f }, "$STOP jumped back: $stopTops")
    assertTrue(stopTops.all { it >= end.stopTop - 1f }, "$STOP cut into the text: $stopTops")
  }

  @Test
  fun whatIsBelowTheCardStaysClearOfItWhileARemovalOpensTheLowStockLine() = runWithStock {
    val cardToWarning = topOf(WARNING) - topOf(NEW_COUNT)
    val warningToRefills = topOf(REFILLS) - topOf(WARNING)
    content = content(left = "5", refills = listOf("2"), isLow = true)

    val warningTops = List(FRAMES_OF_A_CHANGE) {
      advance(FRAME_MILLIS)
      assertClose(cardToWarning, topOf(WARNING) - topOf(NEW_COUNT))
      assertClose(warningToRefills, topOf(REFILLS) - topOf(WARNING))
      topOf(WARNING)
    }

    assertTrue(warningTops.distinct().size > 2, "The low stock line opened at once: $warningTops")
  }

  @Test
  fun aRemovedRefillLeavesOnceTheQuestionHasClosed() = runWithStock {
    val before = topOf(STOP)
    removeTheOldestRefillWithTheQuestion()
    advance(DIALOG_WINDOW_EXIT_MILLIS - 2 * FRAME_MILLIS)
    assertClose(before, topOf(STOP))
    onNodeWithContentDescription("2 tablets, added", substring = true).assertExists()

    advanceToTheEnd()
    assertTrue(topOf(STOP) < before, "The removed refill is still in place")
    onNodeWithContentDescription("2 tablets, added", substring = true).assertDoesNotExist()
  }

  @Test
  fun stockStaysLockedFromTheAnswerUntilTheRemovedRefillLeaves() = runWithStock {
    content = content.copy(step = StockStep.ConfirmingRemoval(content.refillsNewestFirst.last()))
    advance(FRAME_MILLIS)
    content = content.copy(step = StockStep.Changing)
    advance(FRAME_MILLIS)
    onNodeWithText(STOP).assertIsNotEnabled()
    content = content(left = "31", refills = listOf("28"))
    advance(FRAME_MILLIS)
    onNodeWithText(STOP).assertIsNotEnabled()

    advanceToTheEnd()
    onNodeWithText(STOP).assertIsEnabled()
  }

  @Test
  fun stockIsUnlockedAtOnceWhenTheQuestionIsCancelled() = runWithStock {
    content = content.copy(step = StockStep.ConfirmingRemoval(content.refillsNewestFirst.last()))
    advance(FRAME_MILLIS)
    content = content.copy(step = StockStep.Idle)
    advance(FRAME_MILLIS)

    onNodeWithText(STOP).assertIsEnabled()
  }

  @Test
  fun withAnimationsOffARemovedRefillLeavesWithTheQuestion() = runWithStock(AnimationsOff) {
    removeTheOldestRefillWithTheQuestion()
    advance(SWITCH_MILLIS)

    onNodeWithContentDescription("2 tablets, added", substring = true).assertDoesNotExist()
  }

  @Test
  fun withAnimationsOffTheLastRefillIsReplacedAndTheLowStockLineIsThereAtOnce() = runWithStock(AnimationsOff) {
    content = content(left = "3", refills = emptyList(), isLow = true)
    advance(SWITCH_MILLIS)
    val tops = listOf(WARNING, NONE_ADDED, STOP).map { topOf(it) }
    onNodeWithContentDescription("28 tablets, added", substring = true).assertDoesNotExist()
    assertTrue(isVisible(NONE_ADDED))
    advanceToTheEnd()

    listOf(WARNING, NONE_ADDED, STOP).zip(tops).forEach { (text, atOnce) -> assertClose(topOf(text), atOnce) }
  }

  private fun runWithStock(
    effectContext: CoroutineContext = EmptyCoroutineContext,
    test: ComposeUiTest.() -> Unit,
  ) = runComposeUiTest(ComposeUiTestConfig(effectContext = effectContext)) {
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        val shown = heldUntilQuestionIsGone(content)
        FormScrollColumn(PaddingValues()) {
          StockSections(shown, StockNavigation({}, {}, {}, {}, {}, {}), onRemove = {}, onStop = {})
        }
      }
    }
    advance(FRAME_MILLIS)
    test()
  }

  private fun ComposeUiTest.removeTheOldestRefillWithTheQuestion() {
    content = content.copy(step = StockStep.ConfirmingRemoval(content.refillsNewestFirst.last()))
    advance(FRAME_MILLIS)
    content = content(left = "31", refills = listOf("28"))
    advance(FRAME_MILLIS)
  }

  private fun ComposeUiTest.topOf(text: String): Float =
    onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.isVisible(text: String): Boolean {
  val pixels = onNodeWithText(text).captureToImage().toPixelMap()
  val background = pixels[pixels.width - 1, 0]
  return (0 until pixels.height).any { y -> (0 until pixels.width).any { x -> pixels[x, y] != background } }
}

private class FrameOfTheLastRemoval(val rowColour: Color, val isTextVisible: Boolean, val stopTop: Float)

private fun content(left: String, refills: List<String>, isLow: Boolean = false): StockUiState.Content {
  val level = StockLevel.Left(quantity(left))
  val added = refills.map { Refill(id = it.toLong(), quantity = Amount.parse(it), addedAt = countedAt) }
  val shownAt = countedAt.toLocalDateTime(TimeZone.UTC)
  return StockUiState.Content(
    medication = examplin,
    stock = Stock(level, quantity("3"), countedAt, added, LowStockSettings()),
    countedAt = shownAt,
    refillsNewestFirst = added.map { AddedRefill(it, shownAt) },
    lowReason = if (isLow) LowStockReason.FewDaysLeft(level, daysLeft = 3) else null,
  )
}
