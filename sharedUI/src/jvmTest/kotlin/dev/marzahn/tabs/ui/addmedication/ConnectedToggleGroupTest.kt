package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ConnectedToggleGroupTest {
  @Test
  fun screenReadersGetRadioButtonsOfWhichOneIsSelected() = runComposeUiTest {
    var selected by mutableStateOf("Every day")
    setContent {
      TabsTheme {
        ConnectedToggleGroup(
          options = listOf("Every day", "Some days"),
          selected = selected,
          label = { it },
          enabled = true,
          onSelect = { selected = it },
        )
      }
    }
    val isRadioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    onNodeWithText("Some days").assert(isRadioButton).assertIsNotSelected().performClick()

    onNodeWithText("Some days").assertIsSelected()
    onNodeWithText("Every day").assert(isRadioButton).assertIsNotSelected()
  }
}
