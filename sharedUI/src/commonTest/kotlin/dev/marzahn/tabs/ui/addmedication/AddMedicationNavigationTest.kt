package dev.marzahn.tabs.ui.addmedication

import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

class AddMedicationNavigationTest {

  @Test
  fun savingFromTodayLandsOnToday() {
    assertSaveLandsOn(startStack = listOf(Home, AddMedication), expected = listOf(Home))
  }

  @Test
  fun savingFromMedicationsLandsOnToday() {
    assertSaveLandsOn(startStack = listOf(Home, Medications, AddMedication), expected = listOf(Home))
  }

  @Test
  fun closingFromTodayPopsToToday() {
    assertCloseLandsOn(startStack = listOf(Home, AddMedication), expected = listOf(Home))
  }

  @Test
  fun closingFromMedicationsPopsToMedications() {
    assertCloseLandsOn(
      startStack = listOf(Home, Medications, AddMedication),
      expected = listOf(Home, Medications),
    )
  }

  private fun assertSaveLandsOn(startStack: List<NavKey>, expected: List<NavKey>) {
    val backStack = startStack.toMutableList()
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.finishAddMedication()

    assertEquals(expected, backStack, "save from $startStack")
  }

  private fun assertCloseLandsOn(startStack: List<NavKey>, expected: List<NavKey>) {
    val backStack = startStack.toMutableList()
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.closeAddMedication()

    assertEquals(expected, backStack, "close from $startStack")
  }
}
