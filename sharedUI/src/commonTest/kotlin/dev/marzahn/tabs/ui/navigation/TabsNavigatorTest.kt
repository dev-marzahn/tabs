package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class TabsNavigatorTest {

  @Test
  fun replaceAllClearsExistingBackStackAndAddsTargetRoute() {
    val backStack = mutableListOf<NavKey>(FirstRun)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.replaceAll(Home)

    assertEquals(listOf<NavKey>(Home), backStack)
  }

  @Test
  fun navigateAppendsRouteAndPopRemovesTopRoute() {
    val backStack = mutableListOf<NavKey>(Home)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.navigate(AddMedication)
    assertEquals(listOf<NavKey>(Home, AddMedication), backStack)

    navigator.pop()
    assertEquals(listOf<NavKey>(Home), backStack)
  }

  @Test
  fun detachingOlderBackStackDoesNotDetachNewerBackStack() {
    val oldStack = mutableListOf<NavKey>(FirstRun)
    val newStack = mutableListOf<NavKey>(FirstRun)
    val navigator = TabsNavigator()

    navigator.attach(oldStack)
    navigator.attach(newStack)
    navigator.detach(oldStack)
    navigator.replaceAll(Home)

    assertEquals(listOf<NavKey>(FirstRun), oldStack)
    assertEquals(listOf<NavKey>(Home), newStack)
  }
}
