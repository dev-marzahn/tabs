package dev.marzahn.tabs.android.lock

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlinx.datetime.todayIn
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Clock

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HideFromCaptureInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val owner = FakeOwnerPrompt()
  private val koin = GlobalContext.get().apply { loadModules(listOf(askingThrough(owner))) }
  private val lock = koin.get<AppLock>()

  @Before
  fun openOnToday() = koin.get<FirstRunStorage>().markCompleted()

  @Test
  fun turningTheLockOnOrOffHidesOrShowsTabsInScreenshotsAtOnce() {
    ActivityScenario.launch(MainActivity::class.java).use {
      awaitTabsInScreenshots(shown = true)

      lock.turnOnAs(owner)
      awaitTabsInScreenshots(shown = false)

      lock.turnOffAs(owner)
      awaitTabsInScreenshots(shown = true)
    }
  }

  @Test
  fun aSheetAndADialogOpenedWithTheLockOnAreHiddenToo() {
    addMedicationDueLaterToday()
    lock.turnOnAs(owner)
    ActivityScenario.launch(MainActivity::class.java).use {
      compose.waitUntilExactlyOneExists(doseRow, TIMEOUT_MILLIS)
      compose.onNode(doseRow).performClick()
      compose.waitUntilExactlyOneExists(takenAtChip, TIMEOUT_MILLIS)
      compose.waitForIdle()
      awaitTabsInScreenshots(shown = false)

      compose.onNode(takenAtChip).performClick()
      compose.waitUntilExactlyOneExists(hasText("OK"), TIMEOUT_MILLIS)
      compose.waitForIdle()
      awaitTabsInScreenshots(shown = false)
    }
  }

  private fun awaitTabsInScreenshots(shown: Boolean) =
    compose.waitUntil("Tabs is ${if (shown) "shown" else "hidden"} in a screenshot", TIMEOUT_MILLIS) {
      isTabsInAScreenshot() == shown
    }

  private fun isTabsInAScreenshot(): Boolean {
    val screenshotUnlessRefused: Bitmap? = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    val screenshot = screenshotUnlessRefused ?: return false
    val betweenSystemBars = screenshot.height / 8 until screenshot.height * 7 / 8
    val isShown = betweenSystemBars.any { y ->
      (0 until screenshot.width step PIXEL_STEP).any { x -> screenshot.getPixel(x, y) != Color.BLACK }
    }
    screenshot.recycle()
    return isShown
  }

  private fun addMedicationDueLaterToday() = runBlocking {
    koin.get<ScheduleRepository>().addMedicationWithSchedule(
      medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(23, 59), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = koin.get<Clock>().todayIn(koin.get<TimeZoneProvider>().current()),
    )
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
    const val PIXEL_STEP = 8
    val doseRow = hasContentDescription("Examplin", substring = true) and hasClickAction()
    val takenAtChip = hasText("(now)", substring = true) and hasClickAction()
  }
}
