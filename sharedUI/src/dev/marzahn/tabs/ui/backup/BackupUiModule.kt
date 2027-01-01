package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.navigation.SaveBackup
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val backupUiModule = module {
  single { BackupSaver(backupFiles = get(), records = get(), destinations = get()) }
  singleOf(::RestoreFileChooser)
  viewModelOf(::SaveBackupViewModel)
  viewModelOf(::RestoreBackupViewModel)
  navigation<SaveBackup> { SaveBackupScreen(viewModel = koinViewModel()) }
  navigation<RestoreBackup> {
    val navigator = koinInject<TabsNavigator>()
    RestoreBackupScreen(
      viewModel = koinViewModel(),
      fileChooser = koinInject(),
      backupSaver = koinInject(),
      onLeave = { navigator.leave(RestoreBackup) },
      onShowToday = { navigator.leaveFor(RestoreBackup, Home) },
      onSaveBackupFirst = { navigator.navigate(SaveBackup) },
    )
  }
}
