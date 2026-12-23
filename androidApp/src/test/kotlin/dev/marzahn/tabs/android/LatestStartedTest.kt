package dev.marzahn.tabs.android

import androidx.lifecycle.Lifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LatestStartedTest {
  private val replaced = mutableListOf<String>()
  private val screens = LatestStarted<String>(onReplaced = { replaced += it })
  private val first = TestLifecycleOwner().also { screens.follow(it.lifecycle, "first") }
  private val second = TestLifecycleOwner().also { screens.follow(it.lifecycle, "second") }

  @Test
  fun theFirstScreenIsCurrentAgainOnceASecondOneOverItCloses() {
    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.RESUMED)
    first.moveTo(Lifecycle.State.CREATED)
    assertEquals("second", screens.current.value)

    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.DESTROYED)

    assertEquals("first", screens.current.value)
  }

  @Test
  fun aScreenThatNeverStoppedIsCurrentAgainAtOnceWhenTheSecondOneCloses() {
    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.RESUMED)

    second.moveTo(Lifecycle.State.DESTROYED)
    assertEquals("first", screens.current.value)

    first.moveTo(Lifecycle.State.DESTROYED)
    assertNull(screens.current.value)
  }

  @Test
  fun aStoppedScreenIsCurrentAgainOnlyOnceItStarts() {
    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.RESUMED)
    first.moveTo(Lifecycle.State.CREATED)

    second.moveTo(Lifecycle.State.DESTROYED)
    assertNull(screens.current.value)

    first.moveTo(Lifecycle.State.RESUMED)
    assertEquals("first", screens.current.value)
  }

  @Test
  fun onlyAnotherScreenReplacesTheCurrentOne() {
    first.moveTo(Lifecycle.State.RESUMED)
    first.moveTo(Lifecycle.State.CREATED)
    first.moveTo(Lifecycle.State.RESUMED)
    assertEquals(emptyList(), replaced)

    second.moveTo(Lifecycle.State.RESUMED)
    assertEquals(listOf("first"), replaced)
  }
}
