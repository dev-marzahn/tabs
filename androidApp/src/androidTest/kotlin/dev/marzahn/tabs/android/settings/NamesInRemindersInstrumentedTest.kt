package dev.marzahn.tabs.android.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.settings_names
import dev.marzahn.tabs.ui.resources.settings_names_off_body
import dev.marzahn.tabs.ui.resources.settings_names_on_body
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class NamesInRemindersInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()
  private val reminderNames = koin.get<ReminderNames>()

  @Before
  fun setUp() = koin.get<FirstRunStorage>().markCompleted()

  @After
  fun tearDown() {
    runBlocking { reminderNames.setShown(false) }
  }

  @Test
  fun withNoMedicationTheRowIsOneSwitchThatTurnsNamesOnAndOff() {
    val switch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and
      hasText(text(Res.string.settings_names))
    val off = switch and isOff() and hasText(text(Res.string.settings_names_off_body))
    val on = switch and isOn() and hasText(text(Res.string.settings_names_on_body))

    ActivityScenario.launch(MainActivity::class.java).use {
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))

      compose.click(off)
      compose.awaitNode(on)
      assertTrue(reminderNames.areShown.value)

      compose.click(on)
      compose.awaitNode(off)
    }
  }
}
