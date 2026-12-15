package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.navigation.AddMedication
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val addMedicationUiModule = module {
  navigation<AddMedication> {
    AddMedicationScreen()
  }
}
