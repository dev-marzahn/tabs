package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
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
private const val LARGEST_FONT_SCALE = 2f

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
    val longest = "Choose another"
    showPair(longest, "Restore", fontScale = 1f)
    val restingWidth = onNodeWithText("Restore").getBoundsInRoot().width
    assertEquals(1, textLayout(longest).lineCount)

    onNodeWithText("Restore").performTouchInput { down(center) }

    assertTrue(onNodeWithText("Restore").getBoundsInRoot().width > restingWidth)
    assertEquals(1, textLayout(longest).lineCount)
    assertLabelIsWhole(longest)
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

  private fun ComposeUiTest.showPair(first: String, last: String, fontScale: Float) = show(fontScale) {
    TabsButtonPair(
      first = PairedButton(first, TabsButtonStyle.Outlined, onClick = {}),
      last = PairedButton(last, TabsButtonStyle.Filled, onClick = {}),
    )
  }

  private fun ComposeUiTest.show(fontScale: Float, content: @Composable () -> Unit) = setContent {
    CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale)) {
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

  private fun ComposeUiTest.textLayout(label: String): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(label, useUnmergedTree = true)
      .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
    return layouts.single()
  }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.labelStart(label: String): Dp =
  onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot().left

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.heightOf(label: String): Dp = onNodeWithText(label).getBoundsInRoot().height
