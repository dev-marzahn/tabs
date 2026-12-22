package dev.marzahn.tabs.android.lock

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.runShellCommand
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class AppLockInstrumentedTest {
  private val owner = FakeOwnerPrompt()
  private val koin = GlobalContext.get().apply {
    loadModules(listOf(module { single<OwnerPrompt> { owner } }))
  }
  private val lock = koin.get<AppLock>()

  @After
  fun tearDown() {
    runShellCommand("input keyevent KEYCODE_WAKEUP")
    runShellCommand("wm dismiss-keyguard")
  }

  @Test
  fun turningThePhoneWhileTabsAsksDoesNotLockIt() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      turnLockOn()
      runBlocking {
        val ending = async(start = CoroutineStart.UNDISPATCHED) { lock.turnOff("Title") }
        activity.recreate()
        owner.answer(PromptAnswer.Cancelled)
        assertEquals(PromptAnswer.Cancelled, withTimeout(TIMEOUT_MILLIS) { ending.await() })
      }
      assertTrue(lock.isOn.value)
      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  fun leavingForAMomentKeepsTabsOpenAndTheScreenGoingOffLocksIt() {
    ActivityScenario.launch(MainActivity::class.java).use { activity ->
      turnLockOn()

      activity.moveToState(Lifecycle.State.CREATED)
      activity.moveToState(Lifecycle.State.RESUMED)
      assertFalse(lock.isLocked.value)

      runShellCommand("input keyevent KEYCODE_SLEEP")
      runBlocking { withTimeout(TIMEOUT_MILLIS) { lock.isLocked.first { it } } }
    }
  }

  @Test
  fun whatIsKeptReplacesWhatWasKeptBefore() {
    val storage = koin.get<AppLockStorage>()

    for (kept in listOf(KeptAppLock.On, KeptAppLock.TurnedItselfOff, KeptAppLock.On, KeptAppLock.Off)) {
      assertTrue(runBlocking { storage.keep(kept) })
      assertEquals(kept, storage.read())
    }
  }

  private fun turnLockOn() = runBlocking {
    owner.answer(PromptAnswer.Confirmed)
    assertEquals(PromptAnswer.Confirmed, lock.turnOn(TurnOnWords("Title", text = "Text", cancel = "Cancel")))
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
  }
}
