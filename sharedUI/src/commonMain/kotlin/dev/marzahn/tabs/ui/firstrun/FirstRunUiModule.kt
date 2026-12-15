package dev.marzahn.tabs.ui.firstrun

import dev.marzahn.tabs.ui.navigation.FirstRun
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val firstRunUiModule = module {
  navigation<FirstRun> {
    FirstRunScreen()
  }
}
