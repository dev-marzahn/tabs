package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class FormLeftUnderAReminderTest {
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))

  @Test
  fun aCountSavedUnderTheDosesDoesNotOpenStockOverThem() =
    assertDosesStayInFront(
      openedFrom = EditMedication(42L),
      form = StockCount(42L, replacesCount = false),
      behindTheDoses = listOf(Home, EditMedication(42L), Stock(42L)),
    )

  @Test
  fun aRefillSavedUnderTheDosesDoesNotCloseThemToShowStock() =
    assertDosesStayInFront(
      openedFrom = Stock(42L),
      form = AddRefill(42L),
      behindTheDoses = listOf(Home, Stock(42L)),
    )

  private fun assertDosesStayInFront(openedFrom: TabsRoute, form: TabsRoute, behindTheDoses: List<TabsRoute>) {
    val backStack = mutableListOf<NavKey>(Home, openedFrom, form)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showAtOnce(doses)
    navigator.leaveFor(form, Stock(42L))

    assertEquals<List<NavKey>>(behindTheDoses + doses, backStack)
  }
}
