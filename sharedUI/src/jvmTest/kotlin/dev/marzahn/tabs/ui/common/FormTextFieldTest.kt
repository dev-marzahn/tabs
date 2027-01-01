package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class FormTextFieldTest {
  @Test
  fun aLabelAboveTheFieldIsNotCoveredByTheHelpForScreenReaders() = runComposeUiTest {
    setContent {
      TabsTheme {
        Box(Modifier.width(160.dp)) {
          FormTextField(
            value = "",
            onValueChange = {},
            label = FieldLabel("How much you have now", spoken = "How much you have now, in tablets"),
            support = FieldSupport("Count opened packs too.", isError = false),
          )
        }
      }
    }

    val label = boundsOf(hasContentDescription("How much you have now, in tablets"))
    val help = boundsOf(hasText("Count opened packs too."))

    assertFalse(label.overlaps(help), "$label lies under $help")
  }

  private fun ComposeUiTest.boundsOf(matcher: SemanticsMatcher): Rect =
    onNode(matcher, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
}
