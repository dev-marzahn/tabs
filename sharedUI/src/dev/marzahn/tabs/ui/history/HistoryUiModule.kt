package dev.marzahn.tabs.ui.history

import dev.marzahn.tabs.ui.navigation.History
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val historyUiModule = module {
  viewModel {
    HistoryViewModel(
      history = get(),
      medicationRepository = get(),
      scheduleRepository = get(),
      intakeRepository = get(),
      clock = get(),
      timeZoneProvider = get(),
    )
  }
  navigation<History> {
    val navigator = koinInject<TabsNavigator>()
    HistoryScreen(onBack = { navigator.leave(History) })
  }
}
