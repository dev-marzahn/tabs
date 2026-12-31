package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val REFILL_ADDED = "Refill added. 33 tablets left."

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class StockNoticesTest {
  private val harness = StockTestHarness()
  private val screens = StockScreens(harness)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    screens.close()
    Dispatchers.resetMain()
  }

  @Test
  fun aNoticeLeftUnseenIsNotShownOnAnotherMedicationsStock() = onAnEnglishPhone {
    val samplex = Stock(harness.addTabletsWithStock("Samplex", "10").id)
    val examplin = addARefillWithoutSeeingTheNotice()

    screens.navigator.leave(examplin)
    waitForIdle()
    screens.bringToFront()
    screens.navigator.navigate(samplex)
    waitForIdle()

    onNodeWithText("10 tablets left").assertExists()
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()
  }

  @Test
  fun aNoticeLeftUnseenIsNotShownWhenTheSameStockIsOpenedLater() = onAnEnglishPhone {
    val examplin = addARefillWithoutSeeingTheNotice()

    screens.navigator.leave(examplin)
    waitForIdle()
    screens.bringToFront()
    screens.navigator.navigate(examplin)
    waitForIdle()

    onNodeWithText("33 tablets left").assertExists()
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()
  }

  @Test
  fun aNoticeNotYetSeenIsShownAfterThePhoneTurns() = onAnEnglishPhone {
    addARefillWithoutSeeingTheNotice()

    screens.turnThePhone()
    waitForIdle()
    screens.bringToFront()
    waitForIdle()

    onNodeWithText(REFILL_ADDED).assertExists()
  }

  @Test
  fun aFailedRemovalSaysStockHasNotChanged() = onAnEnglishPhone {
    val medicationId = harness.addExamplinWithStock("5").id
    harness.stocks.addRefill(medicationId, Amount.parse("28"))
    harness.stockDao.writeFailure = IllegalStateException("disk full")
    screens.bringToFront()
    screens.backStack += Stock(medicationId)
    setContent { screens.Content() }

    onNodeWithContentDescription("Remove the refill of 28 tablets").performScrollTo().performClick()
    onNodeWithText("Remove").performClick()

    onNodeWithText("Tabs couldn't remove this refill. Your stock hasn't changed.").assertExists()
  }

  @Test
  fun aNoticeSaysWhatHappenedAndWhatIsLeft() = onAnEnglishPhone {
    val left = StockLevel.Left(quantity("5"))
    val beyond = StockLevel.TakenBeyondCount(quantity("2"))
    val messages = mapOf(
      changed(StockChange.CountSet, StockLevel.NoneLeft) to "Stock set: none left.",
      changed(StockChange.RefillAdded, left) to "Refill added. 5 tablets left.",
      changed(StockChange.RefillAdded, beyond) to "Refill added. None left.",
      changed(StockChange.RefillRemoved, left) to "Refill removed. 5 tablets left.",
      changed(StockChange.RefillRemoved, StockLevel.NoneLeft) to "Refill removed. None left.",
      addedFromToday(left) to "Refill added to Examplin. 5 tablets left.",
      addedFromToday(beyond) to "Refill added to Examplin. None left.",
      StockNotice.RefillNotAdded(Home) to "Stock was stopped, so the refill wasn't added.",
      StockNotice.LowStockWarningSaved(medicationId = 1) to "Low stock warning saved.",
      StockNotice.LowStockWarningNotChanged(medicationId = 1) to
        "Stock was stopped, so the warning wasn't changed.",
    )

    setContent {
      Column { messages.keys.forEach { Text(stockNoticeMessage(it)) } }
    }

    messages.values.forEach { onNodeWithText(it).assertExists() }
  }

  private fun changed(change: StockChange, level: StockLevel) =
    StockNotice.Changed(medicationId = 1, change, level, unit = "tablet")

  private fun addedFromToday(level: StockLevel): StockNotice {
    val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
    return StockNotice.RefillAddedFromToday(examplin, level)
  }

  private suspend fun ComposeUiTest.addARefillWithoutSeeingTheNotice(): Stock {
    val medicationId = harness.addExamplinWithStock("5").id
    val stock = Stock(medicationId)
    screens.backStack += listOf(Medications, stock, AddRefill(medicationId))
    setContent { screens.Content() }
    onNode(hasSetTextAction()).performTextInput("28")
    onNodeWithText("Save").performClick()
    waitForIdle()
    onNodeWithText("33 tablets left").assertExists()
    onNodeWithText(REFILL_ADDED).assertDoesNotExist()
    return stock
  }

  private fun onAnEnglishPhone(test: suspend ComposeUiTest.() -> Unit) = runComposeUiTestOnAPhoneSetTo(Locale.UK, test)
}

@OptIn(KoinExperimentalAPI::class)
private class StockScreens(harness: StockTestHarness) {
  val backStack = mutableStateListOf<NavKey>()
  val navigator = TabsNavigator().apply { attach(backStack) }
  private var activity by mutableStateOf(StartedActivity())
  private val viewModels = object : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
  }
  private val koin = koinApplication {
    modules(
      stockUiModule,
      module {
        single { navigator }
        single { ScreenTitleFocus() }
        single { harness.medications }
        single { harness.stocks }
        single { harness.lowStocks }
        single { harness.timeZoneProvider }
        factory { PackSizeFinder(lazyOf(catalogueWithPacksOf()), Dispatchers.Main) }
        navigation<Medications> { Text("Medications") }
      },
    )
  }

  fun bringToFront() {
    activity.lifecycle.currentState = Lifecycle.State.RESUMED
  }

  fun turnThePhone() {
    activity.lifecycle.currentState = Lifecycle.State.DESTROYED
    activity = StartedActivity()
  }

  fun close() = viewModels.viewModelStore.clear()

  @Composable
  fun Content() = key(activity) {
    CompositionLocalProvider(
      LocalLifecycleOwner provides activity,
      LocalViewModelStoreOwner provides viewModels,
    ) {
      KoinIsolatedContext(koin) {
        TabsTheme { Screens() }
      }
    }
  }

  @Composable
  private fun Screens() = NavDisplay(
    backStack = backStack,
    entryDecorators = listOf(
      rememberSaveableStateHolderNavEntryDecorator(),
      rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = koinEntryProvider(),
  )
}

private class StartedActivity : LifecycleOwner {
  override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
}
