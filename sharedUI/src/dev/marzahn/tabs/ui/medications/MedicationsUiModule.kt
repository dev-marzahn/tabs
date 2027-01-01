package dev.marzahn.tabs.ui.medications

import dev.marzahn.tabs.ui.navigation.About
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val medicationsUiModule = module {
  viewModelOf(::MedicationsViewModel)
  navigation<Medications> {
    val navigator = koinInject<TabsNavigator>()
    MedicationsScreen(
      onBack = { navigator.leave(Medications) },
      onOpenAbout = { navigator.navigate(About) },
      onEditMedication = { medicationId -> navigator.navigate(EditMedication(medicationId)) },
      onAddMedication = { navigator.navigate(AddMedication) },
    )
  }
}
