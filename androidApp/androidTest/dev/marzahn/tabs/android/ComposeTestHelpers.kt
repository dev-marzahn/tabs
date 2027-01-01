package dev.marzahn.tabs.android

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals

internal const val APP_UPDATE_TIMEOUT_MILLIS = 15_000L

internal fun text(resource: StringResource, vararg words: Any): String =
  runBlocking { getString(resource, *words) }

@OptIn(ExperimentalTestApi::class)
internal fun ComposeTestRule.awaitNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
  waitUntilExactlyOneExists(matcher, APP_UPDATE_TIMEOUT_MILLIS)
  return onNode(matcher)
}

internal fun ComposeTestRule.click(matcher: SemanticsMatcher) {
  awaitNode(matcher).performClick()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeTestRule.awaitSnackbarToPass(message: String) {
  awaitNode(hasText(message))
  waitUntilDoesNotExist(hasText(message), APP_UPDATE_TIMEOUT_MILLIS)
}

internal fun ComposeTestRule.awaitWindowFocus(activity: ActivityScenario<MainActivity>, hasFocus: Boolean) =
  awaitActivity(activity) { it.hasWindowFocus() == hasFocus }

internal fun ComposeTestRule.awaitKeyboard(activity: ActivityScenario<MainActivity>, isOpen: Boolean) =
  awaitActivity(activity) {
    val insets = ViewCompat.getRootWindowInsets(it.window.decorView)
    insets?.isVisible(WindowInsetsCompat.Type.ime()) == isOpen
  }

internal fun ComposeTestRule.awaitActivity(
  activity: ActivityScenario<MainActivity>,
  isAsExpected: (MainActivity) -> Boolean,
) = waitUntil(APP_UPDATE_TIMEOUT_MILLIS) {
  var isReached = false
  activity.onActivity { isReached = isAsExpected(it) }
  isReached
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertListDisplaysText(text: String) {
  onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
  onNodeWithText(text).assertIsDisplayed()
}

internal fun SemanticsNodeInteractionsProvider.assertStatusDirectlyBelowAmount(
  medication: String,
  amount: String,
  status: String,
) {
  val row = hasContentDescription(medication, substring = true) and
    hasContentDescription(status, substring = true, ignoreCase = true)
  fun boundsInRow(text: SemanticsMatcher) =
    onNode(text and hasAnyAncestor(row), useUnmergedTree = true).getUnclippedBoundsInRoot()
  val amountBounds = boundsInRow(hasText(amount))
  val statusBounds = boundsInRow(hasText(status, substring = true))
  assertEquals("Left edge of \"$status\" on $medication", amountBounds.left, statusBounds.left)
  assertEquals("Top edge of \"$status\" on $medication", amountBounds.bottom, statusBounds.top)
}
