package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class FormLeftUnderAReminderTest {
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))

  @Test
  fun aCountSavedUnderTheDosesDoesNotOpenStockOverThem() =
    assertDosesStayInFrontOf(StockCount(42L, replacesCount = false), openedFrom = EditMedication(42L))

  @Test
  fun aRefillSavedUnderTheDosesDoesNotCloseThemToShowStock() =
    assertDosesStayInFrontOf(AddRefill(42L), openedFrom = Stock(42L))

  private fun assertDosesStayInFrontOf(form: TabsRoute, openedFrom: TabsRoute) {
    val backStack = mutableListOf<NavKey>(Home, openedFrom, form)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showAtOnce(doses)
    navigator.leaveFor(form, Stock(42L))

    assertEquals(listOf<NavKey>(Home, openedFrom, form, doses), backStack)
  }
}
