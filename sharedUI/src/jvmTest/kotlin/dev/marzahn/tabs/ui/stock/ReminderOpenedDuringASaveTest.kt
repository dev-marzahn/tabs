package dev.marzahn.tabs.ui.stock

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Page
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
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

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ReminderOpenedDuringASaveTest {
  private val harness = StockTestHarness()
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun itsDosesStayInFrontWhenTheSaveEnds() = runComposeUiTest {
    val form = StockCount(harness.addExamplin().id, replacesCount = false)
    val backStack = mutableStateListOf<NavKey>(Home, form)
    val navigator = TabsNavigator().apply { attach(backStack) }
    val viewModel =
      StockCountViewModel(form.medicationId, harness.stocks, SavedStateHandle(), harness.reader, harness.notices)
    val storage = CompletableDeferred<Unit>()
    harness.scheduleDao.onBeforeTransaction = { storage.await() }
    show(form, viewModel, backStack, navigator)

    viewModel.type("5")
    viewModel.save()
    navigator.showAtOnce(doses)
    advance(SWITCH_MILLIS)
    storage.complete(Unit)
    advanceToTheEnd()

    assertIs<StockNotice.Changed>(harness.notices.posted.value?.notice)
    assertEquals(listOf(Home, form, doses), backStack.toList())
  }

  private fun ComposeUiTest.show(
    form: StockCount,
    viewModel: StockCountViewModel,
    backStack: List<NavKey>,
    navigator: TabsNavigator,
  ) {
    mainClock.autoAdvance = false
    setContent {
      ProvideScreenTitleFocus {
        TabsTheme {
          val entries = rememberDecoratedNavEntries(
            backStack,
            entryProvider = entryProvider {
              entry<Home> { Page("Today") }
              entry<DoseAnswer> { Page("Doses") }
              entry<StockCount> {
                StockFormScreen(
                  StockFormTexts.FirstCount,
                  viewModel,
                  sectionSpacing = 0.dp,
                  onExit = { exit -> navigator.exitForm(form, form.medicationId, exit) },
                ) { state, focus -> StockCountFields(state, focus, viewModel::onTypedChange) }
              }
            },
          )
          ScreensOf(navigator, entries)
        }
      }
    }
    advanceToTheEnd()
  }
}
