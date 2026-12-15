package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.ui.navigation.DoseAnswer
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val doseAnswerUiModule = module {
  navigation<DoseAnswer> { route ->
    DoseAnswerScreen(dueAt = route.dueAt)
  }
}
