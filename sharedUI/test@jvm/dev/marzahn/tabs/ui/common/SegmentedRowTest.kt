package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val FOUR_TIMES_A_DAY = "½ tablet at 08:00, 12:00, 16:00 and 20:00 · every day"

@OptIn(ExperimentalTestApi::class)
class SegmentedRowTest {
  @Test
  fun aLongSubtitleWrapsInFullAt200PercentFontSize() = runComposeUiTest {
    setContent {
      CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
        TabsTheme {
          Box(Modifier.width(328.dp)) {
            SegmentedRow(
              text = RowText("Placebrin 1 mg", FOUR_TIMES_A_DAY),
              shape = segmentedItemShape(0, 1),
              leadingIcon = { NeutralStatusCircle(Res.drawable.ic_home_pill) },
            )
          }
        }
      }
    }
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(FOUR_TIMES_A_DAY, useUnmergedTree = true)
      .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> assertTrue(read(layouts)) }
    val layout = layouts.single()

    assertTrue(layout.lineCount > 2, "the subtitle takes ${layout.lineCount} lines")
    assertFalse(layout.hasVisualOverflow || layout.isLineEllipsized(layout.lineCount - 1))
  }
}
