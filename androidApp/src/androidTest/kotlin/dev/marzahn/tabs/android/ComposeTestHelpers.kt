package dev.marzahn.tabs.android

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals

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
  val texts = onNode(row, useUnmergedTree = true).onChildren()
  val amountBounds = texts.filterToOne(hasText(amount)).getUnclippedBoundsInRoot()
  val statusBounds = texts.filterToOne(hasText(status, substring = true)).getUnclippedBoundsInRoot()
  assertEquals("Left edge of \"$status\" on $medication", amountBounds.left, statusBounds.left)
  assertEquals("Top edge of \"$status\" on $medication", amountBounds.bottom, statusBounds.top)
}
