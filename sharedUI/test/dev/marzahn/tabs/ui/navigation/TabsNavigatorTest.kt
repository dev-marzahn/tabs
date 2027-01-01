package dev.marzahn.tabs.ui.navigation

import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.ui.stock.StockFormExit
import dev.marzahn.tabs.ui.stock.exitForm
import dev.marzahn.tabs.ui.stock.stockNavigation
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
  fun aNotificationTappedBeforeTheScreensAreThereOpensOverThemOnce() =
    assertOpensOnceTheScreensAreThere(DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0)), TabsNavigator::showAtOnce)

  @Test
  fun aRouteNavigatedToBeforeTheScreensAreThereOpensOverThemOnce() =
    assertOpensOnceTheScreensAreThere(Medications, TabsNavigator::navigate)

  private fun assertOpensOnceTheScreensAreThere(route: TabsRoute, open: TabsNavigator.(TabsRoute) -> Unit) {
    val backStack = mutableListOf<NavKey>(Home)
    val nextStack = mutableListOf<NavKey>(Home)
    val navigator = TabsNavigator()

    navigator.open(route)
    navigator.attach(backStack)
    navigator.attach(nextStack)

    assertEquals(listOf<NavKey>(Home, route), backStack)
    assertEquals(listOf<NavKey>(Home), nextStack)
  }

  @Test
  fun todayOpensAtItsTopOverAnyScreen() {
    val backStack = mutableListOf<NavKey>(Home, Medications, EditMedication(42L))
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showTopOfToday()

    assertEquals(listOf<NavKey>(Home), backStack)
    assertEquals(1, navigator.timesShownAtOnce)
    assertTrue(navigator.isTopOfTodayDue)
  }

  @Test
  fun todayGoesToItsTopWithoutASwitchWhenItIsAlreadyOpen() {
    val backStack = mutableListOf<NavKey>(Home)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showTopOfToday()

    assertEquals(listOf<NavKey>(Home), backStack)
    assertEquals(0, navigator.timesShownAtOnce)
    assertTrue(navigator.isTopOfTodayDue)
  }

  @Test
  fun todayAskedForBeforeTheScreensAreThereOpensOnceTheyAre() {
    val backStack = mutableListOf<NavKey>(Home, Medications)
    val navigator = TabsNavigator()

    navigator.showTopOfToday()
    navigator.attach(backStack)

    assertEquals(listOf<NavKey>(Home), backStack)
    assertTrue(navigator.isTopOfTodayDue)
  }

  @Test
  fun askingForTodayLeavesTheFirstRunOpen() {
    val backStack = mutableListOf<NavKey>(FirstRun)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showTopOfToday()

    assertEquals(listOf<NavKey>(FirstRun), backStack)
    assertFalse(navigator.isTopOfTodayDue)
  }

  @Test
  fun todayWaitsForTheSaveInFrontHoweverItsFormLeaves() {
    val form = EditMedication(42L)
    val exits = listOf<TabsNavigator.() -> Unit>(
      { leave(form) },
      { leaveFor(form, Medications) },
    )

    exits.forEach { exit ->
      val backStack = mutableListOf<NavKey>(Home, Medications, form)
      val navigator = TabsNavigator().apply { attach(backStack) }
      navigator.saveInFront = SaveInFront.Running

      navigator.showTopOfToday()
      assertEquals(form, navigator.currentRoute)
      navigator.exit()

      assertEquals(listOf<NavKey>(Home), backStack)
      assertTrue(navigator.isTopOfTodayDue)
    }
  }

  @Test
  fun aFormWhoseSaveFailedStaysAndNoLongerHoldsTodayBack() {
    val form = EditMedication(42L)
    val backStack = mutableListOf<NavKey>(Home, Medications, form)
    val navigator = TabsNavigator().apply { attach(backStack) }
    navigator.saveInFront = SaveInFront.Running
    navigator.showTopOfToday()

    navigator.saveInFront = SaveInFront.None
    assertEquals(form, navigator.currentRoute)

    navigator.leave(form)
    assertEquals(listOf<NavKey>(Home, Medications), backStack)

    navigator.showTopOfToday()
    assertEquals(listOf<NavKey>(Home), backStack)
  }

  @Test
  fun todayIsNextBehindOnlyDirectlyOverIt() {
    val backStack = mutableListOf<NavKey>(Home)
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.navigate(Medications)
    assertTrue(navigator.isTodayNextBehind)

    navigator.navigate(About)
    assertFalse(navigator.isTodayNextBehind)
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
  fun medicationsOpensFromHomeAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(startStack = listOf(Home), destination = Medications)
  }

  @Test
  fun editMedicationOpensFromMedicationsAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(
      startStack = listOf(Home, Medications),
      destination = EditMedication(medicationId = 42L),
    )
  }

  @Test
  fun addMedicationOpensFromMedicationsAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(startStack = listOf(Home, Medications), destination = AddMedication)
  }

  @Test
  fun logIntakeWithMedicationOpensFromHomeAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(
      startStack = listOf(Home),
      destination = LogIntake(medicationId = 42L),
    )
  }

  @Test
  fun logIntakeWithoutMedicationOpensFromHomeAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(startStack = listOf(Home), destination = LogIntake())
  }

  @Test
  fun editIntakeOpensFromHomeAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(startStack = listOf(Home), destination = EditIntake(intakeId = 7L))
  }

  @Test
  fun historyOpensFromHomeAndLeavesOnce() {
    assertRouteOpensAndLeavesOnce(startStack = listOf(Home), destination = History)
  }

  @Test
  fun stockAndItsCountOpenFromEditMedicationAndLeaveOnce() {
    val editStack = listOf(Home, Medications, EditMedication(medicationId = 42L))

    assertRouteOpensAndLeavesOnce(startStack = editStack, destination = StockCount(42L, replacesCount = false))
    assertRouteOpensAndLeavesOnce(startStack = editStack, destination = Stock(medicationId = 42L))
  }

  @Test
  fun popToOrOpenLeavesEverythingAboveTheRoute() {
    val backStack = mutableListOf<NavKey>(Home, Medications, EditMedication(42L), Stock(42L), StockCount(42L, true))
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.popToOrOpen(EditMedication(42L))
    assertEquals(listOf<NavKey>(Home, Medications, EditMedication(42L)), backStack)

    navigator.popToOrOpen(EditMedication(42L))
    assertEquals(listOf<NavKey>(Home, Medications, EditMedication(42L)), backStack)
  }

  @Test
  fun popToOrOpenAddsARouteThatIsNotThere() {
    val backStack = mutableListOf<NavKey>(Home, EditMedication(42L))

    TabsNavigator().apply { attach(backStack) }.popToOrOpen(Stock(42L))

    assertEquals(listOf<NavKey>(Home, EditMedication(42L), Stock(42L)), backStack)
  }

  @Test
  fun aSavedCountShowsStockWithEditMedicationBehindIt() {
    val stockStack = listOf<NavKey>(Home, Medications, EditMedication(42L), Stock(42L))
    val firstRoute = StockCount(42L, replacesCount = false)
    val newRoute = StockCount(42L, replacesCount = true)
    val firstCount = mutableListOf<NavKey>(Home, Medications, EditMedication(42L), firstRoute)
    val newCount = (stockStack + newRoute).toMutableList()

    TabsNavigator().apply { attach(firstCount) }.exitForm(firstRoute, StockFormExit.To(Stock(42L)))
    TabsNavigator().apply { attach(newCount) }.exitForm(newRoute, StockFormExit.To(Stock(42L)))

    assertEquals(stockStack, firstCount)
    assertEquals(stockStack, newCount)
  }

  @Test
  fun aRefillFormOpenedStraightFromTodayIsGoneHoweverItEnds() {
    val route = AddRefill(42L, openedFromToday = true)
    val screenByExit = mapOf(
      StockFormExit.Closed to emptyList(),
      StockFormExit.To(Home) to emptyList(),
      StockFormExit.To(Medications) to listOf(Medications),
    )

    screenByExit.forEach { (exit, opened) ->
      val backStack = mutableListOf<NavKey>(Home, route)
      TabsNavigator().apply { attach(backStack) }.exitForm(route, exit)
      assertEquals(listOf<NavKey>(Home) + opened, backStack, "$exit")
    }
  }

  @Test
  fun aRefillFromTodayThatEndsBehindAReminderLeavesTodayBehindIt() =
    assertEndsBehindAReminder(
      behind = listOf(Home),
      form = AddRefill(42L, openedFromToday = true),
      destination = Home,
      leaves = listOf(Home),
    )

  @Test
  fun aRefillFromStockThatEndsBehindAReminderLeavesStockBehindIt() =
    assertEndsBehindAReminder(
      behind = listOf(Home, Stock(42L)),
      form = AddRefill(42L),
      destination = Stock(42L),
      leaves = listOf(Home, Stock(42L)),
    )

  @Test
  fun stockThatStopsBehindAReminderLeavesEditMedicationBehindIt() {
    val stock = Stock(42L)

    assertEndsBehindAReminder(
      behind = listOf(Home, Medications, EditMedication(42L)),
      screen = stock,
      leaves = listOf(Home, Medications, EditMedication(42L)),
    ) { stockNavigation(stock).onShowMedication() }
  }

  @Test
  fun stockOfAMedicationGoneBehindAReminderLeavesMedicationsBehindIt() {
    val stock = Stock(42L)

    assertEndsBehindAReminder(
      behind = listOf(Home, Medications, EditMedication(42L)),
      screen = stock,
      leaves = listOf(Home, Medications),
    ) { stockNavigation(stock).onShowMedications() }
  }

  @Test
  fun aLowStockWarningThatEndsBehindAReminderLeavesStockBehindIt() =
    assertEndsBehindAReminder(
      behind = listOf(Home, Stock(42L)),
      form = LowStockWarning(42L),
      destination = Stock(42L),
      leaves = listOf(Home, Stock(42L)),
    )

  @Test
  fun aFirstCountThatEndsBehindAReminderOpensStockBehindIt() =
    assertEndsBehindAReminder(
      behind = listOf(Home, EditMedication(42L)),
      form = StockCount(42L, replacesCount = false),
      destination = Stock(42L),
      leaves = listOf(Home, EditMedication(42L), Stock(42L)),
    )

  private fun assertEndsBehindAReminder(
    behind: List<TabsRoute>,
    form: TabsRoute,
    destination: TabsRoute,
    leaves: List<TabsRoute>,
  ) = assertEndsBehindAReminder(behind, form, leaves) { exitForm(form, StockFormExit.To(destination)) }

  private fun assertEndsBehindAReminder(
    behind: List<TabsRoute>,
    screen: TabsRoute,
    leaves: List<TabsRoute>,
    exit: TabsNavigator.() -> Unit,
  ) {
    val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))
    val backStack = (behind + screen).toMutableList<NavKey>()
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.showAtOnce(doses)
    navigator.exit()

    assertEquals<List<NavKey>>(leaves + doses, backStack)
  }

  @Test
  fun aDoubleTapOnAButtonOpensItsScreenOnce() {
    val backStack = mutableListOf<NavKey>(Home, Stock(42L))
    val navigator = TabsNavigator().apply { attach(backStack) }

    repeat(2) { navigator.navigate(AddRefill(42L)) }

    assertEquals(listOf<NavKey>(Home, Stock(42L), AddRefill(42L)), backStack)
  }

  private fun assertRouteOpensAndLeavesOnce(
    startStack: List<TabsRoute>,
    destination: TabsRoute,
  ) {
    val backStack = startStack.toMutableList<NavKey>()
    val navigator = TabsNavigator().apply { attach(backStack) }

    navigator.navigate(destination)
    assertEquals<List<NavKey>>(startStack + destination, backStack, "navigate($destination) back stack")
    assertEquals(destination, navigator.currentRoute, "navigate($destination) currentRoute")

    repeat(2) { navigator.leave(destination) }
    assertEquals<List<NavKey>>(startStack, backStack, "leaving $destination twice, back stack")
    assertEquals(startStack.last(), navigator.currentRoute, "leaving $destination twice, currentRoute")
  }
}
