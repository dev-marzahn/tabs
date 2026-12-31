package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey

class TabsNavigator {
  private var backStack: MutableList<NavKey>? = null
  private var openOnceAttached: TabsRoute? = null

  val currentRoute: TabsRoute?
    get() = backStack?.lastOrNull() as? TabsRoute

  fun attach(backStack: MutableList<NavKey>) {
    this.backStack = backStack
    openOnceAttached?.let(backStack::add)
    openOnceAttached = null
  }

  fun detach(backStack: MutableList<NavKey>) {
    if (this.backStack === backStack) {
      this.backStack = null
    }
  }

  fun navigate(route: TabsRoute) {
    if (currentRoute == route) return
    if (backStack == null) openOnceAttached = route
    backStack?.add(route)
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
    leave(route)
    popToOrOpen(destination)
  }

  fun popToOrOpen(route: TabsRoute) {
    val stack = backStack ?: return
    if (route !in stack) {
      stack.add(route)
      return
    }
    while (stack.last() != route) stack.popTopRoute()
  }
}
