package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SwitchRowTest {
  @Test
  fun tappingTheRowTurnsItsSwitchOnAndOff() = runComposeUiTest {
    var isOn by mutableStateOf(false)
    setContent {
      TabsTheme {
        SwitchRow(
          label = "Names in reminders",
          subtitle = "Reminders give each medication's name.",
          icon = Res.drawable.ic_notifications_active,
          checked = isOn,
          onCheckedChange = { isOn = it },
          shape = RectangleShape,
        )
      }
    }
    val row = onNode(isToggleable())

    row.assertIsOff().performClick()
    row.assertIsOn().performClick()
    row.assertIsOff()
  }
}
