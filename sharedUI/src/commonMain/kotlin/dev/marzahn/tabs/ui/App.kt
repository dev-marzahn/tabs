package dev.marzahn.tabs.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.navigation.popTopRoute
import dev.marzahn.tabs.ui.navigation.tabsBackStackConfiguration
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(KoinExperimentalAPI::class)
@Composable
fun App(
  modifier: Modifier = Modifier,
  initialRoute: TabsRoute = Home,
) {
  MaterialTheme {
    Surface(modifier = modifier.fillMaxSize()) {
      val backStack = rememberNavBackStack(tabsBackStackConfiguration, initialRoute)
      val entryProvider = koinEntryProvider<NavKey>()
      val entries = rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = listOf(
          rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
          rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider,
      )
      NavDisplay(
        entries = entries,
        onBack = { backStack.popTopRoute() },
      )
    }
  }
}
