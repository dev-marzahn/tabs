package dev.marzahn.tabs.android

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertListDisplaysText(text: String) {
  onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
  onNodeWithText(text).assertIsDisplayed()
}
