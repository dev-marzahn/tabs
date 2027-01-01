package dev.marzahn.tabs.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import kotlin.math.abs
import kotlin.test.assertTrue

private const val PIXEL_TOLERANCE = 2f

@Composable
internal fun Page(
  name: String,
  modifier: Modifier = Modifier,
  onUpperHalf: () -> Unit = {},
  onLowerHalf: () -> Unit = {},
) {
  Column(modifier.fillMaxSize().testTag(name)) {
    Box(Modifier.fillMaxWidth().weight(1f).clickable(onClick = onUpperHalf)) { Text(name) }
    Box(Modifier.fillMaxWidth().weight(1f).clickable(onClick = onLowerHalf))
  }
}

@OptIn(ExperimentalTestApi::class)
internal val ComposeUiTest.windowWidth: Float
  get() = onRoot().fetchSemanticsNode().size.width.toFloat()

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.leftOf(name: String) = positionOnScreen(name, share = 0f)

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.rightOf(name: String) = positionOnScreen(name, share = 1f)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.positionOnScreen(name: String, share: Float): Float {
  val page = onNodeWithTag(name).fetchSemanticsNode()
  return page.layoutInfo.coordinates.localToRoot(Offset(page.size.width * share, 0f)).x
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertShownAlone(name: String) {
  onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag)).assertCountEquals(1)
  assertClose(0f, leftOf(name))
}

internal fun assertBetween(low: Float, high: Float, actual: Float) =
  assertTrue(actual > low && actual < high, "$actual is not between $low and $high")

internal fun assertClose(expected: Float, actual: Float) =
  assertTrue(abs(expected - actual) <= PIXEL_TOLERANCE, "Expected about $expected, was $actual")
