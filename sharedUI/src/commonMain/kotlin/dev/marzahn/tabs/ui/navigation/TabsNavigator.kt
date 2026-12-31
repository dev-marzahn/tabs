package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey

class TabsNavigator {
  private val attached = mutableStateOf<MutableList<NavKey>?>(null, referentialEqualityPolicy())
  private val backStack by attached
  private var showOnceAttached: TabsRoute? = null

  internal var timesShownAtOnce by mutableIntStateOf(0)
    private set

  val currentRoute: TabsRoute?
    get() = backStack?.lastOrNull() as? TabsRoute

  internal val isTodayNextBehind: Boolean
    get() = backStack?.dropLast(1) == listOf(Home)

  fun attach(backStack: MutableList<NavKey>) {
    attached.value = backStack
    showOnceAttached?.let(::showAtOnce)
    showOnceAttached = null
  }

  fun detach(backStack: MutableList<NavKey>) {
    if (attached.value === backStack) attached.value = null
  }

  fun navigate(route: TabsRoute) {
    if (currentRoute == route) return
    val stack = backStack
    if (stack == null) showOnceAttached = route else stack.add(route)
  }

  fun showAtOnce(route: TabsRoute) {
    if (backStack != null && currentRoute != route) timesShownAtOnce++
    navigate(route)
  }

  fun replaceAll(route: TabsRoute) {
    val stack = backStack ?: return
    stack.clear()
    stack.add(route)
  }

  fun pop() {
    backStack?.popTopRoute()
  }

  fun leave(route: TabsRoute) {
    if (currentRoute == route) pop()
  }

  fun leaveFor(route: TabsRoute, destination: TabsRoute) {
    val stack = backStack ?: return
    if (route !in stack) return
    val upToRoute = stack.subList(0, stack.lastIndexOf(route) + 1)
    upToRoute.popTopRoute()
    upToRoute.popToOrOpen(destination)
  }

  fun popToOrOpen(route: TabsRoute) {
    backStack?.popToOrOpen(route)
  }
}

private fun MutableList<NavKey>.popToOrOpen(route: TabsRoute) {
  if (route !in this) {
    add(route)
    return
  }
  while (last() != route) popTopRoute()
}
