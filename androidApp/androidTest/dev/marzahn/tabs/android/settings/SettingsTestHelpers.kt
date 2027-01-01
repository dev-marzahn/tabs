package dev.marzahn.tabs.android.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import org.jetbrains.compose.resources.StringResource

internal fun ComposeTestRule.openSettings() = click(hasContentDescription(text(Res.string.home_action_settings)))

internal fun ComposeTestRule.scrollToSettingsRowAndClick(label: StringResource) {
  awaitNode(hasText(text(label))).performScrollTo().performClick()
}

internal fun switchRow(label: StringResource, line: StringResource): SemanticsMatcher =
  SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and
    hasText(text(label)) and
    hasText(text(line))
