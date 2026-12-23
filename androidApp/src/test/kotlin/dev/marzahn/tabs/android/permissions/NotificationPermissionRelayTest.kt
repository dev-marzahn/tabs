package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.Lifecycle
import dev.marzahn.tabs.android.TestLifecycleOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPermissionRelayTest {
  private val relay = NotificationPermissionRelay()
  private val askedOn = mutableListOf<String>()

  private fun bindScreen(name: String) =
    TestLifecycleOwner().also { screen -> relay.bindTo(screen.lifecycle) { askedOn += name } }

  @Test
  fun resultArrivingWithNoListenerIsDeliveredWhenListenerAttaches() {
    val results = mutableListOf<Boolean>()

    relay.deliverResult(false)
    relay.setResultListener { results.add(it) }

    assertEquals(listOf(false), results)
  }

  @Test
  fun resultArrivingWithListenerDeliversImmediatelyWithoutBuffering() {
    val firstResults = mutableListOf<Boolean>()
    val secondResults = mutableListOf<Boolean>()

    relay.setResultListener { firstResults.add(it) }
    relay.deliverResult(true)
    relay.setResultListener { secondResults.add(it) }

    assertEquals(listOf(true), firstResults)
    assertEquals(emptyList(), secondResults)
  }

  @Test
  fun resultHandedToARecreatedScreenBeforeItStartsIsKeptForTheListener() {
    val results = mutableListOf<Boolean>()
    val stopped = bindScreen("stopped")
    stopped.moveTo(Lifecycle.State.CREATED)
    stopped.moveTo(Lifecycle.State.DESTROYED)
    val recreated = bindScreen("recreated")

    relay.deliverResult(true)
    recreated.moveTo(Lifecycle.State.RESUMED)
    relay.setResultListener { results.add(it) }

    assertEquals(listOf(true), results)
  }

  @Test
  fun stalePendingResultIsClearedOnNewRequest() {
    val results = mutableListOf<Boolean>()

    bindScreen("only").moveTo(Lifecycle.State.RESUMED)
    relay.deliverResult(true)
    assertTrue(relay.request())
    relay.setResultListener { results.add(it) }

    assertEquals(emptyList(), results)
  }

  @Test
  fun stalePendingResultIsClearedWhenNewScreenBinds() {
    val results = mutableListOf<Boolean>()

    relay.deliverResult(true)
    bindScreen("new")
    relay.setResultListener { results.add(it) }

    assertEquals(emptyList(), results)
  }

  @Test
  fun theFirstScreenAsksAgainOnceASecondOneOverItCloses() {
    val first = bindScreen("first")
    first.moveTo(Lifecycle.State.RESUMED)
    first.moveTo(Lifecycle.State.CREATED)
    val second = bindScreen("second")
    second.moveTo(Lifecycle.State.RESUMED)

    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.DESTROYED)

    assertTrue(relay.request())
    assertEquals(listOf("first"), askedOn)
  }

  @Test
  fun aRecreatedScreenAsksUntilItCloses() {
    val old = bindScreen("old")
    old.moveTo(Lifecycle.State.RESUMED)
    old.moveTo(Lifecycle.State.CREATED)
    val recreated = bindScreen("recreated")
    recreated.moveTo(Lifecycle.State.RESUMED)
    old.moveTo(Lifecycle.State.DESTROYED)

    assertTrue(relay.request())
    assertEquals(listOf("recreated"), askedOn)

    recreated.moveTo(Lifecycle.State.DESTROYED)
    assertFalse(relay.request())
  }

  @Test
  fun requestWithoutBoundScreenReturnsFalse() {
    assertFalse(relay.request())
  }
}
