package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.ui.navigation.Home
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val homeUiModule = module {
  navigation<Home> {
    HomeScreen()
  }
}
