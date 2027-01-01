package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.dose.closeDoses
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.LowStockWarning
import dev.marzahn.tabs.ui.navigation.Page
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertShownAlone
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ReminderOpenedDuringASaveTest {
  private val testDispatcher = UnconfinedTestDispatcher()
  private val harness = StockTestHarness()
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))
  private val backStack = mutableStateListOf<NavKey>(Home)
  private val navigator = TabsNavigator().apply { attach(backStack) }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(testDispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun itsDosesStayInFrontOfASavedCountAndCloseToToday() = runComposeUiTest {
    val form = StockCount(harness.addExamplin().id, replacesCount = false)
    val viewModel = StockCountViewModel(form.medicationId, SavedStateHandle(), harness.formStore)
    show(form, StockFormTexts.FirstCount, viewModel) { state, focus ->
      StockCountFields(state, focus[StockFormField.Quantity], viewModel::onTypedChange)
    }

    saveWhileAReminderOpens(viewModel)

    assertIs<StockNotice.Changed>(harness.notices.posted.value?.notice)
    assertDosesInFrontUntilTheyCloseToToday(form)
  }

  @Test
  fun itsDosesStayInFrontOfASavedRefillFromTodayAndCloseToToday() = runComposeUiTest {
    val form = AddRefill(harness.addExamplinWithStock().id, openedFromToday = true)

    saveARefillWhileAReminderOpens(form)

    assertIs<StockNotice.RefillAddedFromToday>(harness.notices.posted.value?.notice)
    assertDosesInFrontUntilTheyCloseToToday(form)
  }

  @Test
  fun itsDosesStayInFrontOfASavedRefillFromStockAndCloseToToday() = runComposeUiTest {
    val form = AddRefill(harness.addExamplinWithStock().id)
    backStack += Stock(form.medicationId)

    saveARefillWhileAReminderOpens(form)

    assertIs<StockNotice.Changed>(harness.notices.posted.value?.notice)
    assertDosesInFrontUntilTheyCloseToToday(form)
  }

  @Test
  fun itsDosesStayInFrontOfASavedLowStockWarningAndCloseToToday() = runComposeUiTest {
    val form = LowStockWarning(harness.addExamplinWithStock().id)
    backStack += Stock(form.medicationId)
    val viewModel = LowStockWarningViewModel(form, SavedStateHandle(), harness.formStore)
    show(form, StockFormTexts.LowStockWarning, viewModel) { state, focus ->
      LowStockWarningFields(state, focus, viewModel::onDaysChange, viewModel::onTypedChange)
    }

    saveWhileAReminderOpens(viewModel)

    assertIs<StockNotice.LowStockWarningSaved>(harness.notices.posted.value?.notice)
    assertDosesInFrontUntilTheyCloseToToday(form)
  }

  private fun ComposeUiTest.saveARefillWhileAReminderOpens(form: AddRefill) {
    val noPackSizes = PackSizeFinder(lazyOf(catalogueWithPacksOf()), testDispatcher)
    val viewModel = AddRefillViewModel(form, SavedStateHandle(), noPackSizes, harness.formStore)
    show(form, StockFormTexts.Refill, viewModel) { state, focus ->
      AddRefillFields(state, focus[StockFormField.Quantity], viewModel::onChoose, viewModel::onTypedChange)
    }
    saveWhileAReminderOpens(viewModel)
  }

  private fun ComposeUiTest.saveWhileAReminderOpens(viewModel: StockFormViewModel<*>) {
    val storage = CompletableDeferred<Unit>()
    harness.scheduleDao.onBeforeTransaction = { storage.await() }

    viewModel.type("5")
    viewModel.save()
    navigator.showAtOnce(doses)
    advance(SWITCH_MILLIS)
    assertNull(harness.notices.posted.value)
    storage.complete(Unit)
    advanceToTheEnd()
  }

  private fun ComposeUiTest.assertDosesInFrontUntilTheyCloseToToday(form: TabsRoute) {
    assertEquals(listOf(form, doses), backStack.takeLast(2))
    assertShownAlone("$doses")

    navigator.closeDoses(doses)
    advanceToTheEnd()

    assertEquals(listOf<NavKey>(Home), backStack.toList())
    assertShownAlone("$Home")
  }

  private fun <Content : StockFormContent> ComposeUiTest.show(
    form: TabsRoute,
    texts: StockFormTexts,
    viewModel: StockFormViewModel<Content>,
    fields: @Composable ColumnScope.(StockFormUiState.Form<Content>, StockFormFocus) -> Unit,
  ) {
    backStack += form
    mainClock.autoAdvance = false
    setContent {
      ProvideScreenTitleFocus(navigator = navigator) {
        TabsTheme {
          val entries = rememberDecoratedNavEntries(backStack) { key ->
            NavEntry(key) { route ->
              if (route == form) {
                StockFormScreen(
                  texts,
                  viewModel,
                  sectionSpacing = 0.dp,
                  onExit = { exit -> navigator.exitForm(form, exit) },
                  fields,
                )
              } else {
                Page("$route")
              }
            }
          }
          ScreensOf(navigator, entries)
        }
      }
    }
    advanceToTheEnd()
  }
}
