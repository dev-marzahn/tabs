package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey

class TabsNavigator {
  private var backStack: MutableList<NavKey>? = null

  val currentRoute: TabsRoute?
    get() = backStack?.lastOrNull() as? TabsRoute

  fun attach(backStack: MutableList<NavKey>) {
    this.backStack = backStack
  }

  fun detach(backStack: MutableList<NavKey>) {
    if (this.backStack === backStack) {
      this.backStack = null
    }
  }

  fun navigate(route: TabsRoute) {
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
}
