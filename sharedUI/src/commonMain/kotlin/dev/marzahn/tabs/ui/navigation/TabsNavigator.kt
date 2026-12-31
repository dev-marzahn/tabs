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
  private var onceAttached: (() -> Unit)? = null
  internal var saveInFront = SaveInFront.None

  internal var timesShownAtOnce by mutableIntStateOf(0)
    private set

  internal var isTopOfTodayDue by mutableStateOf(false)

  val currentRoute: TabsRoute?
    get() = backStack?.lastOrNull() as? TabsRoute

  internal val isTodayNextBehind: Boolean
    get() = backStack?.dropLast(1) == listOf(Home)

  fun attach(backStack: MutableList<NavKey>) {
    attached.value = backStack
    onceAttached?.invoke()
    onceAttached = null
  }

  fun detach(backStack: MutableList<NavKey>) {
    if (attached.value === backStack) attached.value = null
  }

  fun navigate(route: TabsRoute) {
    if (currentRoute == route) return
    val stack = backStack
    if (stack == null) onceAttached = { showAtOnce(route) } else stack.add(route)
  }

  fun showAtOnce(route: TabsRoute) {
    if (backStack != null && currentRoute != route) timesShownAtOnce++
    navigate(route)
  }

  fun showTopOfToday() {
    val stack = backStack
    when {
      stack == null -> onceAttached = ::showTopOfToday
      saveInFront != SaveInFront.None -> saveInFront = SaveInFront.RunningBeforeToday
      Home in stack -> {
        if (currentRoute != Home) timesShownAtOnce++
        stack.popToOrOpen(Home)
        isTopOfTodayDue = true
      }
    }
  }

  fun replaceAll(route: TabsRoute) {
    val stack = backStack ?: return
    stack.clear()
    stack.add(route)
  }

  fun pop() {
    backStack?.popTopRoute()
  }

  fun leave(route: TabsRoute): HeldBackToday {
    if (currentRoute != route) return HeldBackToday.None
    pop()
    return endSaveWithTodayIfHeldBack()
  }

  fun leaveFor(route: TabsRoute, destination: TabsRoute): HeldBackToday {
    val stack = backStack?.takeIf { route in it } ?: return HeldBackToday.None
    val upToRoute = stack.subList(0, stack.lastIndexOf(route) + 1)
    upToRoute.popTopRoute()
    upToRoute.popToOrOpen(destination)
    return endSaveWithTodayIfHeldBack()
  }

  fun popToOrOpen(route: TabsRoute) {
    backStack?.popToOrOpen(route)
  }

  internal fun openTodayIfHeldBack(): HeldBackToday {
    if (saveInFront != SaveInFront.RunningBeforeToday) return HeldBackToday.None
    saveInFront = SaveInFront.None
    showTopOfToday()
    return HeldBackToday.Opened
  }

  private fun endSaveWithTodayIfHeldBack(): HeldBackToday =
    openTodayIfHeldBack().also { saveInFront = SaveInFront.None }
}

enum class HeldBackToday { None, Opened }

private fun MutableList<NavKey>.popToOrOpen(route: TabsRoute) {
  if (route !in this) {
    add(route)
    return
  }
  while (last() != route) popTopRoute()
}
