package dev.marzahn.tabs.ui.intake

import dev.marzahn.tabs.ui.navigation.EditIntake
import dev.marzahn.tabs.ui.navigation.LogIntake
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val intakeUiModule = module {
  navigation<LogIntake> {
    LogIntakePlaceholderScreen()
  }
  navigation<EditIntake> {
    EditIntakePlaceholderScreen()
  }
}
