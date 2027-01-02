package dev.marzahn.tabs.android.lock

import android.content.Intent
import android.os.Build
import android.widget.EditText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.TEST_PIN
import dev.marzahn.tabs.android.clearTestPin
import dev.marzahn.tabs.android.runShellCommand
import dev.marzahn.tabs.android.setTestPin
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.UnlockMeans
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class SystemOwnerPromptInstrumentedTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val prompt = GlobalContext.get().get<SystemOwnerPrompt>()
  private val asksNoTestWaitsFor = CoroutineScope(Dispatchers.Main)

  @After
  fun tearDown() {
    clearTestPin()
  }

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.Q)
  fun aSecondScreenOfTabsThatClosedLeavesTheFirstAbleToAsk() = withTabsOpen { first ->
    setPin()
    val second = openTabsAgain()
    instrumentation.runOnMainSync(second::finish)
    second.lifecycle.awaitState(Lifecycle.State.DESTROYED)
    first.awaitState(Lifecycle.State.RESUMED)

    val answer = startAsking()
    first.awaitState(Lifecycle.State.CREATED)
    enterPin()

    assertEquals(PromptAnswer.Confirmed, withTimeout(timeout) { answer.await() })
  }

  @Test
  fun aSecondScreenOfTabsOverAnOpenPromptCancelsIt() = withTabsOpen {
    setPin()
    val answer = startAsking()
    instrumentation.waitForIdleSync()

    openTabsAgain()

    assertEquals(PromptAnswer.Cancelled, withTimeout(timeout) { answer.await() })
  }

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.Q)
  @OptIn(ExperimentalCoroutinesApi::class)
  fun anAskItsCallerGaveUpLastsUntilItsScreenLockPageCloses() = withTabsOpen { tabs ->
    setPin()
    val givenUp = startAsking()
    tabs.awaitState(Lifecycle.State.CREATED)

    givenUp.cancel()
    instrumentation.waitForIdleSync()
    assertFalse(givenUp.isCompleted)

    enterPin()
    withTimeout(timeout) { givenUp.join() }
    assertTrue(givenUp.getCompletionExceptionOrNull() is CancellationException)
  }

  private fun withTabsOpen(test: suspend (tabs: Lifecycle) -> Unit) {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      lateinit var tabs: Lifecycle
      scenario.onActivity { tabs = it.lifecycle }
      runBlocking { test(tabs) }
    }
  }

  private fun setPin() {
    setTestPin()
    assertNotEquals(UnlockMeans.NoScreenLock, prompt.unlockMeans())
    instrumentation.setInTouchMode(true)
  }

  private fun enterPin() {
    val focusedField = By.clazz(EditText::class.java).focused(true)
    val pinField = UiDevice.getInstance(instrumentation)
      .wait(Until.findObject(focusedField), timeout.inWholeMilliseconds)
    assertNotNull("The screen lock page never focused its PIN field", pinField)
    runShellCommand("input text $TEST_PIN")
    runShellCommand("input keyevent KEYCODE_ENTER")
  }

  private fun startAsking(): Deferred<PromptAnswer> =
    asksNoTestWaitsFor.async(start = CoroutineStart.UNDISPATCHED) { prompt.askForBiometricOrScreenLock("Title") }

  private fun openTabsAgain(): MainActivity {
    val anotherWayIn = Intent("another way in", null, instrumentation.targetContext, MainActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return instrumentation.startActivitySync(anotherWayIn) as MainActivity
  }

  private suspend fun Lifecycle.awaitState(state: Lifecycle.State) = withTimeout(timeout) {
    currentStateFlow.first { it == state }
  }

  private companion object {
    val timeout = 10.seconds
  }
}
