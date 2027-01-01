package dev.marzahn.tabs.ui.settings

import dev.marzahn.tabs.ui.navigation.SaveBackup
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val settingsUiModule = module {
  viewModelOf(::SettingsViewModel)
  navigation<Settings> {
    val navigator = koinInject<TabsNavigator>()
    SettingsScreen(
      viewModel = koinViewModel(),
      backupSaver = koinInject(),
      restoreFileChooser = koinInject(),
      onBack = { navigator.leave(Settings) },
      onSaveBackup = { navigator.navigate(SaveBackup) },
    )
  }
}
