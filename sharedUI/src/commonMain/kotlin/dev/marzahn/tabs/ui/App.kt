package dev.marzahn.tabs.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.ui.lock.BehindAppLock
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.navigation.keepSecondTapFromStockAndEditMedication
import dev.marzahn.tabs.ui.navigation.tabsBackStackConfiguration
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.koin.compose.koinInject
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI

@Composable
fun App(
  modifier: Modifier = Modifier,
  initialRoute: TabsRoute = Home,
) {
  val restoreId by koinInject<ScreenWrites>().lastRestoreId.collectAsState()
  val restoreIdAtOpening = remember { restoreId }
  key(restoreId) {
    ScreensOfOneRestore(restoreId, if (restoreId == restoreIdAtOpening) initialRoute else Home, modifier)
  }
}

@OptIn(KoinExperimentalAPI::class)
@Composable
private fun ScreensOfOneRestore(restoreId: Int, initialRoute: TabsRoute, modifier: Modifier = Modifier) {
  val screenWrites = koinInject<ScreenWrites>()
  TabsTheme {
    Surface(modifier = modifier.fillMaxSize()) {
      val backStack = rememberNavBackStack(tabsBackStackConfiguration, initialRoute)
      val navigator = koinInject<TabsNavigator>()
      DisposableEffect(navigator, backStack) {
        navigator.attach(backStack)
        screenWrites.onlyRestoredDataIsOnScreen(restoreId)
        onDispose { navigator.detach(backStack) }
      }
      val entries = rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = listOf(
          rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
          rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = koinEntryProvider(),
      )
      BehindAppLock(backStack) {
        NavDisplay(
          entries = entries,
          modifier = Modifier.keepSecondTapFromStockAndEditMedication(backStack),
          onBack = navigator::pop,
        )
      }
    }
  }
}
