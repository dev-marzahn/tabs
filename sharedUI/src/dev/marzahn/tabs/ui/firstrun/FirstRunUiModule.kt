package dev.marzahn.tabs.ui.firstrun

import dev.marzahn.tabs.ui.navigation.FirstRun
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val firstRunUiModule = module {
  viewModelOf(::FirstRunViewModel)
  navigation<FirstRun> {
    val navigator = koinInject<TabsNavigator>()
    FirstRunScreen(
      onComplete = { navigator.replaceAll(Home) },
    )
  }
}
