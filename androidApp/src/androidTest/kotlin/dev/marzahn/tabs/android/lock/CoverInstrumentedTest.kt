package dev.marzahn.tabs.android.lock

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.awaitWindowFocus
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.medications.openFormForExamplin
import dev.marzahn.tabs.android.medications.openTimePicker
import dev.marzahn.tabs.android.runShellCommand
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.android.withOnScreenKeyboard
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.lock_title
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

@RunWith(AndroidJUnit4::class)
class CoverInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val owner = FakeOwnerPrompt()
  private val time = TestTimeSource()
  private val koin = GlobalContext.get().apply {
    loadModules(
      listOf(
        module {
          single<OwnerPrompt> { owner }
          single<TimeSource> { time }
        },
      ),
    )
  }
  private val lock = koin.get<AppLock>()

  @Before
  fun openOnToday() = koin.get<FirstRunStorage>().markCompleted()

  @After
  fun closeShade() {
    runShellCommand("cmd statusbar collapse")
  }

  @Test
  @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
  fun aDialogOpenSinceBeforeTheLockWentOnIsCoveredWithItsScreenUntilTheShadeCloses() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      compose.openFormForExamplin(activity)
      compose.openTimePicker()
      lock.turnOnAs(owner)

      runShellCommand("cmd statusbar expand-notifications")
      awaitWindowsOfFormAndDialog(covered = true)

      runShellCommand("cmd statusbar collapse")
      awaitWindowsOfFormAndDialog(covered = false)
      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
  fun theCursorsHandleClosesBehindAPlainWindowThatGoesWithTheShade() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      compose.openFormForExamplin(activity)
      compose.click(hasSetTextAction() and hasText("Examplin"))
      Espresso.closeSoftKeyboard()
      val handle = awaitWindowOverTheForm()
      lock.turnOnAs(owner)

      runShellCommand("cmd statusbar expand-notifications")
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { !handle.isAttachedToWindow }
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { plainWindow()?.isLaidOut == true }
      activity.onActivity { assertEquals(it.window.decorView.boundsOnScreen(), plainWindow()?.boundsOnScreen()) }

      runShellCommand("cmd statusbar collapse")
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { plainWindow() == null }
      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
  fun theKeyboardStaysClosedWhenTabsIsOpenedAgainFromTheLauncher() = withOnScreenKeyboard {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      compose.openFormForExamplin(activity)
      lock.turnOnAs(owner)
      compose.click(hasSetTextAction() and hasText("Examplin"))
      awaitSystemReportsKeyboard(isShown = true)

      activity.onActivity { it.moveTaskToBack(true) }
      compose.awaitWindowFocus(activity, hasFocus = false)
      awaitSystemReportsKeyboard(isShown = false)
      openTabsFromTheLauncher()
      compose.awaitWindowFocus(activity, hasFocus = true)
      UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).waitForIdle()

      assertFalse(systemReportsKeyboard())
      compose.click(hasSetTextAction() and hasText("Examplin"))
      awaitSystemReportsKeyboard(isShown = true)
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
  fun aMinuteUnderTheShadeMakesTabsAsk() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      lock.turnOnAs(owner)
      activity.keepShadeOverTabsForAMinute()
      compose.awaitNode(hasText(text(Res.string.lock_title)))
    }
  }

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.R)
  fun beforeAndroid12TheShadeNeitherCoversNorLocksTabs() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      lock.turnOnAs(owner)
      activity.keepShadeOverTabsForAMinute {
        activity.onActivity { assertFalse(it.findViewById<View>(android.R.id.content).isCovered()) }
      }
      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
  fun aLockedTabsAsksAgainOnceTheShadeOverItCloses() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      activity.lockAndCancelThePrompt()
      activity.keepShadeOverTabsForAMinute()
      awaitAsksToUnlock(2)
    }
  }

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.R)
  fun beforeAndroid12ALockedTabsDoesNotAskAgainOnceTheShadeOverItCloses() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      activity.lockAndCancelThePrompt()
      activity.keepShadeOverTabsForAMinute()
      compose.waitForIdle()
      assertEquals(1, asksToUnlock())
    }
  }

  private fun ActivityScenario<MainActivity>.lockAndCancelThePrompt() {
    compose.awaitWindowFocus(this, hasFocus = true)
    lock.turnOnAs(owner)
    onActivity { koin.get<BiometricAppLock>().lock() }
    awaitAsksToUnlock(1)
    owner.answer(PromptAnswer.Cancelled)
    compose.waitForIdle()
  }

  private fun awaitAsksToUnlock(count: Int) =
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { asksToUnlock() == count }

  private fun asksToUnlock() = owner.asks.value.count { it == Ask.BiometricOrScreenLock }

  private fun ActivityScenario<MainActivity>.keepShadeOverTabsForAMinute(underTheShade: () -> Unit = {}) {
    compose.awaitWindowFocus(this, hasFocus = true)
    runShellCommand("cmd statusbar expand-notifications")
    compose.awaitWindowFocus(this, hasFocus = false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) awaitTabsBehind()
    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    underTheShade()
    time += 1.minutes
    runShellCommand("cmd statusbar collapse")
    compose.awaitWindowFocus(this, hasFocus = true)
    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
  }

  @RequiresApi(Build.VERSION_CODES.S)
  private fun awaitTabsBehind() {
    val isTabsBehind = koin.get<FrontWatch>().isTabsBehind
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { isTabsBehind.value }
  }

  private fun awaitWindowsOfFormAndDialog(covered: Boolean) {
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) {
      windowsWithContents().all { it.findViewById<View>(android.R.id.content).isCovered() == covered }
    }
    assertEquals(2, windowsWithContents().size)
  }

  private fun windowsWithContents() = WindowInspector.getGlobalWindowViews().filter { it !is PlainWindow }

  private fun plainWindow() = WindowInspector.getGlobalWindowViews().lastOrNull() as? PlainWindow

  private fun View.boundsOnScreen(): Rect {
    val (left, top) = IntArray(2).also(::getLocationOnScreen)
    return Rect(left, top, left + width, top + height)
  }

  private fun awaitWindowOverTheForm(): View {
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { WindowInspector.getGlobalWindowViews().size == 2 }
    return WindowInspector.getGlobalWindowViews().last()
  }

  private fun awaitSystemReportsKeyboard(isShown: Boolean) =
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { systemReportsKeyboard() == isShown }

  private fun systemReportsKeyboard() = "mInputShown=true" in runShellCommand("dumpsys input_method")

  private fun openTabsFromTheLauncher() {
    val tabs = ComponentName(InstrumentationRegistry.getInstrumentation().targetContext, MainActivity::class.java)
    runShellCommand(
      "am start -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER} " +
        "--activity-reset-task-if-needed -n ${tabs.flattenToString()}",
    )
  }

  private fun View.isCovered() = layerType == View.LAYER_TYPE_HARDWARE
}
