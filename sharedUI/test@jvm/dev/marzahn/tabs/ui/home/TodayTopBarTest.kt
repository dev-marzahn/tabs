package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class TodayTopBarTest {
  @Test
  fun theDateLeavesTheScrolledHeaderInLargeTextOrANarrowWindowAndComesBackAtTheTop() {
    listOf(
      Screen(360.dp, fontScale = 1.15f),
      Screen(360.dp, fontScale = 1.5f),
      Screen(360.dp, fontScale = 2f),
      Screen(320.dp, fontScale = 1f),
    ).forEach { screen ->
      runComposeUiTest {
        showHeader(LocalDate(2026, 9, 23), screen)
        assertWholeAtTheTop("Wednesday 23 September")

        onNodeWithTag(LIST).performTouchInput { swipeUp() }
        assertOneRow()
        onNodeWithText("Wednesday 23 September").assertDoesNotExist()

        repeat(2) { onNodeWithTag(LIST).performTouchInput { swipeDown() } }
        assertWholeAtTheTop("Wednesday 23 September")
      }
    }
  }

  @Test
  fun theDateStaysUnderASmallerTitleInTheScrolledHeaderOn360DpAtFontScale100() = runComposeUiTest {
    showHeader(LocalDate(2026, 5, 1), Screen(360.dp, fontScale = 1f))
    val titleHeightAtTheTop = onNodeWithText("Today").getUnclippedBoundsInRoot().height

    onNodeWithTag(LIST).performTouchInput { swipeUp() }

    assertOneRow()
    assertWhole("Friday 1 May")
    assertTrue(onNodeWithText("Today").getUnclippedBoundsInRoot().height < titleHeightAtTheTop)
  }

  private fun ComposeUiTest.assertWholeAtTheTop(date: String) {
    assertTitleIsWholeOnOneLine()
    assertWhole(date)
    assertActionsAreWholeInTheirRow()
  }

  private fun ComposeUiTest.assertOneRow() {
    assertEquals(ActionsRowHeight, onNodeWithTag(HEADER).getUnclippedBoundsInRoot().height)
    assertTitleIsWholeOnOneLine()
    assertActionsAreWholeInTheirRow()
  }

  private fun ComposeUiTest.assertActionsAreWholeInTheirRow() {
    listOf("History", "Medications", "Settings").forEach { action ->
      val node = onNodeWithContentDescription(action)
      assertInsideHeader(node)
      val bounds = node.getUnclippedBoundsInRoot()
      assertEquals(ActionsRowHeight, bounds.top + bounds.bottom, "$action isn't centred in a row of $ActionsRowHeight")
    }
  }

  private fun ComposeUiTest.assertWhole(text: String) {
    val node = onNodeWithText(text)
    assertInsideHeader(node)
    val layout = node.textLayout()
    assertFalse(layout.didOverflowHeight || layout.isLineEllipsized(layout.lineCount - 1), "\"$text\" is cut off")
  }

  private fun ComposeUiTest.assertTitleIsWholeOnOneLine() {
    assertWhole("Today")
    assertEquals(1, onNodeWithText("Today").textLayout().lineCount)
  }

  private fun ComposeUiTest.assertInsideHeader(node: SemanticsNodeInteraction) {
    val header = onNodeWithTag(HEADER).getUnclippedBoundsInRoot()
    val bounds = node.assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(
      bounds.top >= header.top && bounds.bottom <= header.bottom &&
        bounds.left >= header.left && bounds.right <= header.right,
      "$bounds reaches out of the header's $header",
    )
  }

  private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { readLayouts -> assertTrue(readLayouts(layouts)) }
    return layouts.single()
  }

  private fun ComposeUiTest.showHeader(today: LocalDate, screen: Screen) {
    val window = WindowOfSize(DpSize(screen.width, 640.dp))
    setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, screen.fontScale), LocalWindowInfo provides window) {
        ProvideScreenTitleFocus {
          TabsTheme {
            val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
            Column(Modifier.size(window.containerDpSize).nestedScroll(scrollBehavior.nestedScrollConnection)) {
              Box(Modifier.testTag(HEADER)) {
                TodayTopBar(today, scrollBehavior, TodayTopBarNavigation({}, {}, {}))
              }
              Column(Modifier.weight(1f).testTag(LIST).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.fillMaxWidth().height(1_000.dp))
              }
            }
          }
        }
      }
    }
  }

  private class Screen(val width: Dp, val fontScale: Float)

  private class WindowOfSize(override val containerDpSize: DpSize) : WindowInfo {
    override val isWindowFocused = true
  }

  private companion object {
    const val HEADER = "header"
    const val LIST = "list"
    val ActionsRowHeight = TopAppBarDefaults.LargeAppBarCollapsedHeight
  }
}
