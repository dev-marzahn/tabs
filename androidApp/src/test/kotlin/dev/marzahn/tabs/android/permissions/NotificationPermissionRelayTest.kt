package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPermissionRelayTest {

  @Test
  fun resultArrivingWithNoListenerIsDeliveredWhenListenerAttaches() {
    val relay = NotificationPermissionRelay()
    val results = mutableListOf<Boolean>()

    relay.deliverResult(false)
    relay.setResultListener { results.add(it) }

    assertEquals(listOf(false), results)
  }

  @Test
  fun resultArrivingWithListenerDeliversImmediatelyWithoutBuffering() {
    val relay = NotificationPermissionRelay()
    val firstResults = mutableListOf<Boolean>()
    val secondResults = mutableListOf<Boolean>()

    relay.setResultListener { firstResults.add(it) }
    relay.deliverResult(true)
    relay.setResultListener { secondResults.add(it) }

    assertEquals(listOf(true), firstResults)
    assertEquals(emptyList(), secondResults)
  }

  @Test
  fun stalePendingResultIsClearedOnNewRequest() {
    val relay = NotificationPermissionRelay()
    val results = mutableListOf<Boolean>()

    relay.bindLauncher { }
    relay.deliverResult(true)
    assertTrue(relay.request())
    relay.setResultListener { results.add(it) }

    assertEquals(emptyList(), results)
  }

  @Test
  fun stalePendingResultIsClearedWhenNewLauncherBinds() {
    val relay = NotificationPermissionRelay()
    val results = mutableListOf<Boolean>()

    relay.deliverResult(true)
    relay.bindLauncher { }
    relay.setResultListener { results.add(it) }

    assertEquals(emptyList(), results)
  }

  @Test
  fun unbindingOlderLauncherDoesNotClearNewerLauncher() {
    val relay = NotificationPermissionRelay()
    var firstCalls = 0
    var secondCalls = 0
    val firstLauncher: () -> Unit = { firstCalls++ }
    val secondLauncher: () -> Unit = { secondCalls++ }

    relay.bindLauncher(firstLauncher)
    relay.bindLauncher(secondLauncher)
    relay.unbindLauncher(firstLauncher)

    assertTrue(relay.request())
    assertEquals(0, firstCalls)
    assertEquals(1, secondCalls)
  }

  @Test
  fun bindToLifecyclePreservesNewerLauncherAcrossActivityRecreation() {
    val relay = NotificationPermissionRelay()
    val oldOwner = TestLifecycleOwner()
    val newOwner = TestLifecycleOwner()
    var oldCalls = 0
    var newCalls = 0

    relay.bindTo(oldOwner.lifecycle) { oldCalls++ }
    oldOwner.moveTo(Lifecycle.State.CREATED)
    relay.bindTo(newOwner.lifecycle) { newCalls++ }
    newOwner.moveTo(Lifecycle.State.CREATED)

    oldOwner.moveTo(Lifecycle.State.DESTROYED)

    assertTrue(relay.request())
    assertEquals(0, oldCalls)
    assertEquals(1, newCalls)

    newOwner.moveTo(Lifecycle.State.DESTROYED)
    assertFalse(relay.request())
  }

  @Test
  fun requestWithoutBoundLauncherReturnsFalse() {
    val relay = NotificationPermissionRelay()

    assertFalse(relay.request())
  }

  private class TestLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this)

    override val lifecycle: Lifecycle
      get() = registry

    fun moveTo(state: Lifecycle.State) {
      registry.currentState = state
    }
  }
}
