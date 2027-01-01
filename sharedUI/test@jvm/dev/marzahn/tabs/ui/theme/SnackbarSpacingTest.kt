package dev.marzahn.tabs.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MarginAroundASnackbar = 12f
private const val LeastSpace = 14f
private const val SpaceBesideText = 16f
private const val SpaceBelowButtons = 4f
private const val LeastButtonRowHeight = 48f
private const val RoundingToWholePixels = 1f

private const val JustBelowTheLimit = 1.49f
private const val TheLimit = 1.5f
private const val LargestFontScale = 2f

private const val RoomOnToday = 484f
private const val RoomOnMedications = 556f
private const val LongestMessageOnToday =
  "The restore was cut off, so nothing was restored. " +
    "Tabs couldn't set its reminders, but its doses still appear here."
private const val MessageWithALongNameOnMedications =
  "Examplin Hydrochloride 100 mg modified-release restored, " +
    "but Tabs couldn't set its reminders. Its doses still appear on Today."

@OptIn(ExperimentalTestApi::class)
class SnackbarSpacingTest {
  @Test
  fun aSnackbarWithNothingBelowItsTextHasTheSameSpaceAboveAndBelowIt() {
    for (fontScale in listOf(1f, JustBelowTheLimit, LargestFontScale)) {
      for (lineCount in 1..3) {
        for (buttons in Buttons.entries.filter { it.areBesideTheTextAt(fontScale) }) {
          val message = List(lineCount) { "Examplin" }.joinToString("\n")
          assertEvenSpace(TestSnackbar(message, buttons), fontScale)
        }
      }
    }
  }

  @Test
  fun fromTheLimitTryAgainAndCloseAreInARowBelowTheText() {
    for (fontScale in listOf(TheLimit, LargestFontScale)) {
      for (message in listOf("Examplin", LongestMessageOnToday)) {
        assertButtonsBelowText(TestSnackbar(message, Buttons.TryAgainAndClose), fontScale)
      }
    }
  }

  @Test
  fun longMessagesWithTryAgainFitASmallPhoneAtTheLargestFontSize() {
    assertFits(LongestMessageOnToday, RoomOnToday)
    assertFits(MessageWithALongNameOnMedications, RoomOnMedications)
  }

  private fun assertEvenSpace(snackbar: TestSnackbar, fontScale: Float) {
    val shown = measure(snackbar, fontScale)
    val above = shown.text.top - shown.container.top
    val below = shown.container.bottom - shown.text.bottom

    val case = "$snackbar at font scale $fontScale: $shown"
    assertEquals(above, below, RoundingToWholePixels, case)
    assertTrue(minOf(above, below) >= LeastSpace, case)
    for (button in shown.buttons) {
      assertTrue(button.left >= shown.text.right, case)
      assertEquals(shown.container.center.y, button.center.y, RoundingToWholePixels, case)
    }
  }

  private fun assertButtonsBelowText(snackbar: TestSnackbar, fontScale: Float) {
    val shown = measure(snackbar, fontScale)
    val (tryAgain, close) = shown.buttons
    val rowTop = shown.text.bottom + LeastSpace
    val rowBottom = shown.container.bottom - SpaceBelowButtons

    val case = "$snackbar at font scale $fontScale: $shown"
    assertEquals(LeastSpace, shown.text.top - shown.container.top, RoundingToWholePixels, case)
    assertEquals(SpaceBesideText, shown.text.left - shown.container.left, RoundingToWholePixels, case)
    assertTrue(shown.container.right - shown.text.right >= SpaceBesideText - RoundingToWholePixels, case)
    assertTrue(rowBottom - rowTop >= LeastButtonRowHeight - RoundingToWholePixels, case)
    assertEquals(rowTop, shown.buttons.minOf { it.top }, RoundingToWholePixels, case)
    assertEquals(rowBottom, shown.buttons.maxOf { it.bottom }, RoundingToWholePixels, case)
    assertTrue(tryAgain.right <= close.left, case)
    assertEquals(shown.container.right, close.right, RoundingToWholePixels, case)
  }

  private fun assertFits(message: String, room: Float) {
    val shown = measure(TestSnackbar(message, Buttons.TryAgainAndClose), LargestFontScale)
    assertTrue(shown.container.height <= room, "$message needs ${shown.container.height} dp of $room dp")
  }

  private fun measure(snackbar: TestSnackbar, fontScale: Float): ShownSnackbar {
    lateinit var shown: ShownSnackbar
    runComposeUiTest {
      setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
          TabsTheme {
            val hostState = remember { SnackbarHostState() }
            LaunchedEffect(hostState) { hostState.showSnackbar(snackbar) }
            Box(Modifier.width(360.dp)) { TabsSnackbarHost(hostState) }
          }
        }
      }
      shown = measureShown(snackbar.message)
    }
    return shown
  }

  private fun ComposeUiTest.measureShown(message: String) = ShownSnackbar(
    container = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
      .fetchSemanticsNode().boundsInRoot.deflate(MarginAroundASnackbar),
    text = onNodeWithText(message, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot,
    buttons = onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.touchBoundsInRoot },
  )

  private data class ShownSnackbar(val container: Rect, val text: Rect, val buttons: List<Rect>)

  private enum class Buttons(val actionLabel: String?, val hasClose: Boolean) {
    None(actionLabel = null, hasClose = false),
    Close(actionLabel = null, hasClose = true),
    TryAgainAndClose(actionLabel = "Try again", hasClose = true),
    ;

    fun areBesideTheTextAt(fontScale: Float) = this != TryAgainAndClose || fontScale < TheLimit
  }

  private data class TestSnackbar(override val message: String, val buttons: Buttons) : SnackbarVisuals {
    override val actionLabel = buttons.actionLabel
    override val withDismissAction = buttons.hasClose
    override val duration = SnackbarDuration.Indefinite
  }
}
