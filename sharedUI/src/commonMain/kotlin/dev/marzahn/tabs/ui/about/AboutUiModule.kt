package dev.marzahn.tabs.ui.about

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.navigation.About
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
internal val aboutUiModule = module {
  navigation<About> {
    val navigator = koinInject<TabsNavigator>()
    AboutScreen(version = installedVersionName(), onBack = { navigator.leave(About) })
  }
}

@Composable
internal expect fun installedVersionName(): String
