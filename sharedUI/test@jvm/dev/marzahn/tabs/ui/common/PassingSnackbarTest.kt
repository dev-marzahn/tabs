package dev.marzahn.tabs.ui.common

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PassingSnackbarTest {
  private val dispatcher = StandardTestDispatcher()
  private val host = SnackbarHostState()
  private val screen = object : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this)
  }
  private var acknowledgements = 0

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    screen.lifecycle.currentState = Lifecycle.State.RESUMED
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aSnackbarLeftWhileAnotherOneIsUpIsNotAcknowledged() = runTest(dispatcher) {
    val other = launch { host.showSnackbar("Other") }
    runCurrent()
    val waiting = launchPassingSnackbar()

    waiting.cancel()
    runCurrent()

    assertEquals(0, acknowledgements)
    other.cancel()
  }

  @Test
  fun aSnackbarLeftWhileItIsUpIsAcknowledgedOnce() = runTest(dispatcher) {
    val other = launch { host.showSnackbar("Other") }
    runCurrent()
    val passing = launchPassingSnackbar()
    other.cancel()
    settle()
    letItBeSeen()
    assertEquals("Backup saved", host.currentSnackbarData?.visuals?.message)
    assertEquals(0, acknowledgements)

    passing.cancel()
    runCurrent()

    assertEquals(1, acknowledgements)
  }

  @Test
  fun aSnackbarGoneWhileTheScreenWasPausedIsShownAgainOnReturn() = runTest(dispatcher) {
    val other = launch { host.showSnackbar("Other") }
    runCurrent()
    launchPassingSnackbar()
    screen.lifecycle.currentState = Lifecycle.State.STARTED
    other.cancel()
    settle()
    assertEquals("Backup saved", host.currentSnackbarData?.visuals?.message)
    host.currentSnackbarData?.dismiss()
    settle()
    assertEquals(null, host.currentSnackbarData)
    assertEquals(0, acknowledgements)

    screen.lifecycle.currentState = Lifecycle.State.RESUMED
    settle()
    letItBeSeen()
    assertEquals("Backup saved", host.currentSnackbarData?.visuals?.message)
    host.currentSnackbarData?.dismiss()
    settle()

    assertEquals(null, host.currentSnackbarData)
    assertEquals(1, acknowledgements)
  }

  @Test
  fun aSnackbarCoveredAsSoonAsItIsUpIsNotAcknowledged() = runTest(dispatcher) {
    val covered = launchPassingSnackbar()
    assertEquals("Backup saved", host.currentSnackbarData?.visuals?.message)

    screen.lifecycle.currentState = Lifecycle.State.STARTED
    letItBeSeen()
    covered.cancel()
    runCurrent()

    assertEquals(0, acknowledgements)
  }

  context(scope: TestScope)
  private fun launchPassingSnackbar() = scope.launch {
    host.showPassingSnackbar("Backup saved", screen.lifecycle) { acknowledgements++ }
  }.also { settle() }

  context(scope: TestScope)
  private fun letItBeSeen() = scope.advanceTimeBy(1.seconds)

  context(scope: TestScope)
  private fun settle() {
    scope.runCurrent()
    Snapshot.sendApplyNotifications()
    scope.runCurrent()
  }
}
