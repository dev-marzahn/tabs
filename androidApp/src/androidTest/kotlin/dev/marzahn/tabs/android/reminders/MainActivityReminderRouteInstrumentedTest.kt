package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import kotlinx.datetime.LocalDateTime
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityReminderRouteInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private var previousTimeFormat: String? = null

  @Before
  fun setUp() {
    previousTimeFormat = runShellCommand("settings get system time_12_24").trim().takeIf {
      it == "12" || it == "24"
    }
    runShellCommand("settings put system time_12_24 24")
  }

  @After
  fun tearDown() {
    val previous = previousTimeFormat
    if (previous != null) {
      runShellCommand("settings put system time_12_24 $previous")
    } else {
      runShellCommand("settings delete system time_12_24")
    }
  }

  @Test
  fun coldLaunchWithDueAtExtraOpensDoseAnswerScreen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val intent = Intent(context, MainActivity::class.java).apply {
      putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())
    }

    ActivityScenario.launch<MainActivity>(intent).use {
      compose.waitUntilExactlyOneExists(hasText("Due at 08:00"), SCREEN_LOAD_TIMEOUT_MS)
    }
  }

  @Test
  fun reopeningFromRecentAppsLeavesTheReminderTabsWasOpenedWithAndShowsToday() {
    GlobalContext.get().get<FirstRunStorage>().markCompleted()
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
      putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, LocalDateTime(2026, 12, 15, 8, 0).toString())
    }

    ActivityScenario.launch<MainActivity>(intent).use {
      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
    }
  }

  @Test
  fun newIntentWhileRunningNavigatesToDoseAnswerScreen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val launchIntent = Intent(context, MainActivity::class.java)
    val dueAt = LocalDateTime(2026, 12, 15, 9, 30)
    val tapIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TOP or
        Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())
    }

    ActivityScenario.launch<MainActivity>(launchIntent).use {
      compose.waitForIdle()
      context.startActivity(tapIntent)
      compose.waitUntilExactlyOneExists(hasText("Due at 09:30"), SCREEN_LOAD_TIMEOUT_MS)
    }
  }

  private fun runShellCommand(command: String): String =
    InstrumentationRegistry.getInstrumentation().uiAutomation
      .executeShellCommand(command)
      .let { descriptor ->
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
      }

  private companion object {
    const val SCREEN_LOAD_TIMEOUT_MS = 5_000L
  }
}
