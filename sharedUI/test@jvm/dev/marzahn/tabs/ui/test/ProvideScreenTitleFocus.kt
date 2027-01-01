package dev.marzahn.tabs.ui.test

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@Composable
internal fun ProvideScreenTitleFocus(
  vararg extraModules: Module,
  navigator: TabsNavigator = remember { TabsNavigator() },
  content: @Composable () -> Unit,
) {
  val koin = remember {
    val screens = module {
      single { ScreenTitleFocus() }
      single { navigator }
    }
    koinApplication { modules(screens, *extraModules) }
  }
  KoinIsolatedContext(koin, content)
}
