package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import kotlinx.datetime.LocalDateTime
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeoutException

@RunWith(AndroidJUnit4::class)
class MainActivityReminderRouteInstrumentedTest {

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
      assertTrue(awaitVisibleText("Due at 08:00"))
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
      InstrumentationRegistry.getInstrumentation().waitForIdleSync()
      assertTrue(
        awaitVisibleText("Due at 09:30") {
          context.startActivity(tapIntent)
        },
      )
    }
  }

  private fun runShellCommand(command: String): String =
    InstrumentationRegistry.getInstrumentation().uiAutomation
      .executeShellCommand(command)
      .let { descriptor ->
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
      }

  private fun awaitVisibleText(
    text: String,
    action: (() -> Unit)? = null,
  ): Boolean {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    if (action == null && hasVisibleText(text)) return true
    return try {
      uiAutomation.executeAndWaitForEvent(
        action ?: {},
        { hasVisibleText(text) },
        WINDOW_UPDATE_TIMEOUT_MS,
      )
      true
    } catch (_: TimeoutException) {
      hasVisibleText(text)
    }
  }

  private fun hasVisibleText(text: String): Boolean {
    val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
      ?: return false
    return containsText(root, text)
  }

  private fun containsText(node: AccessibilityNodeInfo?, target: String): Boolean =
    node != null && (
      node.text?.toString()?.contains(target) == true ||
        (0 until node.childCount).any { index -> containsText(node.getChild(index), target) }
      )

  private companion object {
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
