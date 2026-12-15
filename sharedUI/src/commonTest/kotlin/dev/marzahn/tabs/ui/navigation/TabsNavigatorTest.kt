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

  @Test
  fun medicationsOpensFromHomeAndPopsBack() {
    assertRouteOpensAndPopsBack(startStack = listOf(Home), destination = Medications)
  }

  @Test
  fun editMedicationOpensFromMedicationsAndPopsBack() {
    assertRouteOpensAndPopsBack(
      startStack = listOf(Home, Medications),
      destination = EditMedication(medicationId = 42L),
    )
  }

  @Test
  fun addMedicationOpensFromMedicationsAndPopsBack() {
    assertRouteOpensAndPopsBack(startStack = listOf(Home, Medications), destination = AddMedication)
  }

  @Test
  fun logIntakeWithMedicationOpensFromHomeAndPopsBack() {
    assertRouteOpensAndPopsBack(
      startStack = listOf(Home),
      destination = LogIntake(medicationId = 42L),
    )
  }

  @Test
  fun logIntakeWithoutMedicationOpensFromHomeAndPopsBack() {
    assertRouteOpensAndPopsBack(startStack = listOf(Home), destination = LogIntake())
  }

  @Test
  fun editIntakeOpensFromHomeAndPopsBack() {
    assertRouteOpensAndPopsBack(startStack = listOf(Home), destination = EditIntake(intakeId = 7L))
  }

  @Test
  fun historyOpensFromHomeAndPopsBack() {
    assertRouteOpensAndPopsBack(startStack = listOf(Home), destination = History)
  }

  private fun assertRouteOpensAndPopsBack(
    startStack: List<TabsRoute>,
    destination: TabsRoute,
  ) {
    val backStack = startStack.toMutableList<NavKey>()
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.navigate(destination)
    assertEquals<List<NavKey>>(startStack + destination, backStack, "navigate($destination) back stack")
    assertEquals(destination, navigator.currentRoute, "navigate($destination) currentRoute")

    navigator.pop()
    assertEquals<List<NavKey>>(startStack, backStack, "pop($destination) back stack")
    assertEquals(startStack.last(), navigator.currentRoute, "pop($destination) currentRoute")
  }
}
