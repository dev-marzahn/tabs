package dev.marzahn.tabs.ui.stock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.LowStockWarning
import dev.marzahn.tabs.ui.navigation.Page
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertShownAlone
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class TodayOpenedDuringASaveTest {
  private val harness = StockTestHarness()
  private val storage = CompletableDeferred<Unit>()
  private val backStack = mutableStateListOf<NavKey>(Home)
  private val navigator = TabsNavigator().apply { attach(backStack) }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun itOpensOnceTheSaveHasEndedAndNoMessageIsLeftForStock() = runComposeUiTest {
    val medicationId = harness.addExamplin().id
    askForTodayWhileSaving(StockCount(medicationId, replacesCount = false))

    storage.complete(Unit)
    advanceToTheEnd()

    assertEquals(quantity("5"), harness.stocks.observe(medicationId).first()?.count)
    assertNull(harness.notices.posted.value)
    assertEquals(listOf<NavKey>(Home), backStack.toList())
    assertShownAlone("$Home")
  }

  @Test
  fun itSaysThatNothingWasSavedForAMedicationThatIsGone() = runComposeUiTest {
    val medicationId = harness.addExamplin().id
    askForTodayWhileSaving(StockCount(medicationId, replacesCount = false))
    harness.scheduleDao.onBeforeTransaction = {}
    harness.medications.archive(medicationId)

    storage.complete(Unit)
    advanceToTheEnd()

    val posted = assertNotNull(harness.notices.posted.value)
    assertEquals(StockNotice.MedicationGone to Home, posted.notice to posted.screen)
    assertEquals(listOf<NavKey>(Home), backStack.toList())
  }

  @Test
  fun aFormWhoseSaveFailsStaysWithItsEntry() = runComposeUiTest {
    val form = StockCount(harness.addExamplin().id, replacesCount = false)
    askForTodayWhileSaving(form)

    storage.completeExceptionally(IllegalStateException("Disk full"))
    advanceToTheEnd()

    assertEquals(listOf(Home, form), backStack.toList())
    onNodeWithText("5").assertExists()
  }

  @Test
  fun aSaveAfterTodayWasOpenedStillSaysSoOnStock() {
    val stock = Stock(medicationId = 1)
    val form = LowStockWarning(medicationId = 1)
    navigator.showTopOfToday()
    navigator.navigate(stock)
    navigator.navigate(form)
    harness.notices.post(StockNotice.LowStockWarningSaved(medicationId = 1))

    navigator.exitFormWithNotice(form, StockFormExit.To(stock), harness.notices)

    assertEquals(stock, harness.notices.posted.value?.screen)
  }

  private fun ComposeUiTest.askForTodayWhileSaving(form: StockCount) {
    val viewModel = StockCountViewModel(form.medicationId, SavedStateHandle(), harness.formStore)
    backStack += form
    show(form, viewModel)
    harness.scheduleDao.onBeforeTransaction = { storage.await() }
    viewModel.type("5")
    viewModel.save()
    advanceToTheEnd()

    navigator.showTopOfToday()
    advanceToTheEnd()
    assertEquals(form, navigator.currentRoute)
  }

  private fun ComposeUiTest.show(form: StockCount, viewModel: StockCountViewModel) {
    mainClock.autoAdvance = false
    setContent {
      ProvideScreenTitleFocus(navigator = navigator) {
        TabsTheme {
          val entries = rememberDecoratedNavEntries(backStack) { key ->
            NavEntry(key) { route -> if (route == form) CountForm(form, viewModel) else Page("$route") }
          }
          ScreensOf(navigator, entries)
        }
      }
    }
    advanceToTheEnd()
  }

  @Composable
  private fun CountForm(form: StockCount, viewModel: StockCountViewModel) =
    StockFormScreen(
      StockFormTexts.FirstCount,
      viewModel,
      sectionSpacing = 0.dp,
      onExit = { navigator.exitFormWithNotice(form, it, harness.notices) },
    ) { state, focus -> StockCountFields(state, focus[StockFormField.Quantity], viewModel::onTypedChange) }
}
