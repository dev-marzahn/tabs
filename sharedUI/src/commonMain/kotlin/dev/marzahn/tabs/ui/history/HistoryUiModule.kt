package dev.marzahn.tabs.ui.history

import dev.marzahn.tabs.ui.navigation.History
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val historyUiModule = module {
  navigation<History> {
    HistoryPlaceholderScreen()
  }
}
