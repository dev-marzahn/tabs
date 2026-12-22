package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.ui.navigation.SaveBackup
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val backupUiModule = module {
  singleOf(::BackupSaver)
  viewModelOf(::SaveBackupViewModel)
  navigation<SaveBackup> { SaveBackupScreen(viewModel = koinViewModel()) }
}
