package dev.marzahn.tabs.android.lock

import androidx.lifecycle.Lifecycle
import dev.marzahn.tabs.android.TestLifecycleOwner
import dev.marzahn.tabs.logic.lock.PromptAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class AskerTest {
  private val dispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun anAskGivenUpLastsAsLongAsAScreenLockPageCoversTabs() = runTest(dispatcher) {
    val asker = Asker()
    val tabs = TestLifecycleOwner().also { it.moveTo(Lifecycle.State.CREATED) }
    val ask = asker.newAsk()

    backgroundScope.launch { asker.giveUpOnceInFront(tabs.lifecycle, closePrompt = {}) }
    advanceTimeBy(1.minutes)
    assertFalse(ask.isCompleted)

    tabs.moveTo(Lifecycle.State.RESUMED)
    assertEquals(PromptAnswer.Cancelled, ask.await())
  }
}
