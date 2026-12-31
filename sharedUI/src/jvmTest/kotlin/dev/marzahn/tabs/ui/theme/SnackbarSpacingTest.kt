package dev.marzahn.tabs.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MarginAroundASnackbar = 12f
private const val LeastSpace = 14f
private const val RoundingToWholePixels = 1f

@OptIn(ExperimentalTestApi::class)
class SnackbarSpacingTest {
  @Test
  fun everySnackbarHasTheSameSpaceAboveAndBelowItsText() {
    for (fontScale in listOf(1f, 2f)) {
      for (lineCount in 1..3) {
        for (buttons in Buttons.entries) {
          runComposeUiTest { assertEvenSpace(TestSnackbar(lineCount, buttons), fontScale) }
        }
      }
    }
  }

  private fun ComposeUiTest.assertEvenSpace(snackbar: TestSnackbar, fontScale: Float) {
    setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        TabsTheme {
          val hostState = remember { SnackbarHostState() }
          LaunchedEffect(hostState) { hostState.showSnackbar(snackbar) }
          Box(Modifier.width(360.dp)) { SnackbarHost(hostState) }
        }
      }
    }

    val host = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithText(snackbar.message, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    val above = text.top - host.top - MarginAroundASnackbar
    val below = host.bottom - text.bottom - MarginAroundASnackbar

    val case = "$snackbar at font scale $fontScale: $above above, $below below"
    assertEquals(above, below, RoundingToWholePixels, case)
    assertTrue(minOf(above, below) >= LeastSpace, case)
  }

  private enum class Buttons(val actionLabel: String?, val hasClose: Boolean) {
    None(actionLabel = null, hasClose = false),
    Close(actionLabel = null, hasClose = true),
    TryAgainAndClose(actionLabel = "Try again", hasClose = true),
  }

  private data class TestSnackbar(val lineCount: Int, val buttons: Buttons) : SnackbarVisuals {
    override val message = List(lineCount) { "Examplin" }.joinToString("\n")
    override val actionLabel = buttons.actionLabel
    override val withDismissAction = buttons.hasClose
    override val duration = SnackbarDuration.Indefinite
  }
}
