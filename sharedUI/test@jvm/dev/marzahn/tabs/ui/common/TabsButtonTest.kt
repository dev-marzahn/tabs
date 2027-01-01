package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val SmallPhone = 360.dp
private val GapAndSpareWidth = 32.dp
private val RoundingTolerance = 1.dp
private val Density450Dpi = Density(450f / 160f)
private const val LARGEST_FONT_SCALE = 2f
private const val FRAMES_UNTIL_THE_PRESS_SETTLES = 60

@Composable
private fun PairLabelled(first: String, last: String) = TabsButtonPair(
  first = PairedButton(first, TabsButtonStyle.Outlined, onClick = {}),
  last = PairedButton(last, TabsButtonStyle.Filled, onClick = {}),
)

@OptIn(ExperimentalTestApi::class)
class TabsButtonTest {
  @Test
  fun aPairSharesItsRowEqually() = runComposeUiTest {
    showPair("Skip", "Take", fontScale = 1f)

    val skip = onNodeWithText("Skip").getBoundsInRoot()
    val take = onNodeWithText("Take").getBoundsInRoot()

    assertEquals(skip.width, take.width)
    assertEquals(skip.top, take.top)
    assertTrue(take.left > skip.right)
  }

  @Test
  fun aPressedButtonGrowsWithoutBreakingItsNeighboursLabel() = runComposeUiTest {
    var pairWidth by mutableStateOf<Dp?>(null)
    show(Density450Dpi) {
      when (val width = pairWidth) {
        null -> TabsButton("Not now", onClick = {}, TabsButtonStyle.Outlined, size = TabsButtonSize.Medium)
        else -> Box(Modifier.width(width)) { PairLabelled("Not now", "Take") }
      }
    }
    val widthNeeded = onNodeWithText("Not now").getBoundsInRoot().width
    pairWidth = widthNeeded * 2 + GapAndSpareWidth
    val restingWidth = onNodeWithText("Take").getBoundsInRoot().width
    assertLabelIsWholeOnOneLine("Not now")

    mainClock.autoAdvance = false
    onNodeWithText("Take").performTouchInput { down(center) }

    repeat(FRAMES_UNTIL_THE_PRESS_SETTLES) {
      mainClock.advanceTimeByFrame()
      assertLabelIsWholeOnOneLine("Not now")
    }
    assertTrue(onNodeWithText("Take").getBoundsInRoot().width > restingWidth)
    assertTrue(onNodeWithText("Not now").getBoundsInRoot().width > widthNeeded - RoundingTolerance)
  }

  @Test
  fun aPairWithALabelTooLongForHalfTheRowStacksWithTheLastOnTop() = runComposeUiTest {
    showPair("Choose another file", "Restore", fontScale = LARGEST_FONT_SCALE)

    val first = onNodeWithText("Choose another file").getBoundsInRoot()
    val last = onNodeWithText("Restore").getBoundsInRoot()

    assertEquals(SmallPhone, first.width)
    assertEquals(SmallPhone, last.width)
    assertTrue(first.top > last.bottom)
    assertLabelIsWhole("Choose another file")
    assertLabelIsWhole("Restore")
  }

  @Test
  fun aLabelTooLongForItsButtonWrapsAndTheButtonGrows() = runComposeUiTest {
    val label = "Delete medication and everything recorded for it"
    show(fontScale = LARGEST_FONT_SCALE) {
      Column {
        TabsButton(label, onClick = {}, TabsButtonStyle.Outlined)
        TabsButton("Delete", onClick = {}, TabsButtonStyle.Outlined)
      }
    }

    assertLabelIsWhole(label)
    assertTrue(heightOf(label) > heightOf("Delete"))
  }

  @Test
  fun aWrappedLabelIsCentredInAButtonWithItsOwnContent() = runComposeUiTest {
    val label = "Delete medication and everything recorded for it"
    show(fontScale = LARGEST_FONT_SCALE) {
      TabsButton(TabsButtonStyle.Outlined, onClick = {}) { Text(label) }
    }

    val layout = textLayout(label)
    val shortestLine = (0 until layout.lineCount).minBy(layout.multiParagraph::getLineWidth)
    val spaceBefore = layout.getLineLeft(shortestLine)
    val spaceAfter = layout.size.width - layout.getLineRight(shortestLine)
    assertTrue(layout.lineCount > 1)
    assertTrue(spaceBefore > 1f)
    assertEquals(spaceBefore, spaceAfter, absoluteTolerance = 1f)
  }

  @Test
  fun aTextButtonsLabelStartsWhereMaterialsDoes() = runComposeUiTest {
    show(fontScale = 1f) {
      Column {
        TextButton(onClick = {}) { Text("Material's label") }
        TabsButton("The label of Tabs", onClick = {}, TabsButtonStyle.Text)
      }
    }

    assertEquals(labelStart("Material's label"), labelStart("The label of Tabs"))
  }

  private fun ComposeUiTest.showPair(first: String, last: String, fontScale: Float) =
    show(fontScale) { PairLabelled(first, last) }

  private fun ComposeUiTest.show(fontScale: Float, content: @Composable () -> Unit) =
    show(Density(density = 1f, fontScale), content)

  private fun ComposeUiTest.show(density: Density, content: @Composable () -> Unit) = setContent {
    CompositionLocalProvider(LocalDensity provides density) {
      TabsTheme { Box(Modifier.width(SmallPhone)) { content() } }
    }
  }

  private fun ComposeUiTest.assertLabelIsWhole(label: String) {
    val layout = textLayout(label)
    val lines = 0 until layout.lineCount
    assertFalse(layout.didOverflowHeight, "$label lacks lines")
    assertTrue(lines.all { layout.multiParagraph.getLineWidth(it) <= layout.size.width }, "$label is cut off")
    assertFalse(lines.any(layout::isLineEllipsized), "$label ends in an ellipsis")
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertLabelIsWholeOnOneLine(label: String) {
  assertEquals(1, textLayout(label).lineCount, "$label wraps")
  val button = onNodeWithText(label).getUnclippedBoundsInRoot()
  val text = onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
  assertTrue(text.left >= button.left && text.right <= button.right, "$label runs past its button")
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.textLayout(label: String): TextLayoutResult {
  val layouts = mutableListOf<TextLayoutResult>()
  onNodeWithText(label, useUnmergedTree = true)
    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
  return layouts.single()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.labelStart(label: String): Dp =
  onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot().left

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.heightOf(label: String): Dp = onNodeWithText(label).getBoundsInRoot().height
