package dev.marzahn.tabs.ui.medications

import dev.marzahn.tabs.ui.navigation.Medications
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val medicationsUiModule = module {
  navigation<Medications> {
    MedicationsPlaceholderScreen()
  }
}
